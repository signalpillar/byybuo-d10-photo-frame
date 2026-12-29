#!/usr/bin/env bb
(ns app
  "Build, install and test the Photo Frame app."
  (:require [babashka.fs :as fs]
            [babashka.http-client :as http]
            [babashka.process :as p]
            [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [frame]
            [packages]))

(def settings (:app frame/config))
(def package (:package settings))
(def source (fs/file frame/root "android" "app"))
(def build (fs/file frame/root "build" "app"))
(def apk (fs/file build "photo-frame.apk"))
(def keystore (fs/file frame/root "signing" "photo-frame.p12"))
(def key-password (fs/file frame/root "signing" "password.txt"))

(defn zxing []
  (let [{:keys [url sha256]} (:zxing settings)
        file (fs/file frame/root "build" "zxing.jar")]
    (when-not (fs/exists? file)
      (fs/create-dirs (fs/parent file))
      (io/copy (:body (http/get url {:as :stream})) file))
    (when-not (= sha256 (frame/sha256 file))
      (fs/delete file)
      (frame/fail "The QR library does not match the pinned SHA-256."))
    (str file)))

(defn signing-key! []
  (when-not (fs/exists? keystore)
    (fs/create-dirs (fs/parent keystore))
    (spit key-password (str/replace (str (random-uuid)) "-" ""))
    (p/shell "keytool" "-genkeypair" "-keystore" (str keystore) "-storetype" "PKCS12" "-alias" "frame"
             "-storepass:file" (str key-password) "-keyalg" "RSA" "-keysize" "2048" "-validity" "10000"
             "-dname" "CN=Photo Frame")))

(defn build! []
  (let [{:keys [sdk build-tools platform]} (:android frame/config)
        home (str/trim (:out (p/shell {:out :string} "mise" "where" sdk)))
        tool #(str home "/build-tools/" build-tools "/" %)
        android-jar (str home "/platforms/" platform "/android.jar")
        library (zxing)
        file #(str (fs/file build %))]
    (fs/delete-tree build)
    (fs/create-dirs (file "classes"))
    (signing-key!)
    (apply p/shell "javac" "-nowarn" "-Xlint:-options" "-source" "8" "-target" "8"
           "-cp" (str android-jar ":" library) "-d" (file "classes")
           (map str (fs/glob (fs/file source "src") "*.java")))
    (apply p/shell (tool "d8") "--release" "--min-api" "21" "--lib" android-jar "--output" (file "") library
           (map str (fs/glob (file "classes") "**.class")))
    (p/shell (tool "aapt2") "link" "-I" android-jar "--manifest" (str (fs/file source "AndroidManifest.xml"))
             "-A" (str (fs/file source "assets")) "-o" (file "unsigned.apk"))
    (p/shell {:dir (file "")} "zip" "-q" "unsigned.apk" "classes.dex")
    (p/shell (tool "zipalign") "-f" "4" (file "unsigned.apk") (file "aligned.apk"))
    (p/shell (tool "apksigner") "sign" "--ks" (str keystore) "--ks-pass" (str "file:" key-password)
             "--out" (str apk) (file "aligned.apk"))
    (p/shell (tool "apksigner") "verify" "--min-sdk-version" "23" (str apk))
    (println (format "OK: %s (%d KB)" apk (quot (fs/size apk) 1024)))))

(defn install []
  (let [device (packages/serial)]
    (p/shell "adb" "-s" device "install" "-r" (str apk))
    (println "OK: the app is on the frame. Frameo stays active.")))

(defn open []
  (println (packages/read-frame (packages/serial) (str "am start -n " package "/.SlideActivity"))))

(def home-component (str package "/" package ".Home"))

(defn home
  "Make this app the start screen, then disable Frameo."
  []
  (let [device (packages/serial)]
    (println (packages/read-frame device (str "pm enable " home-component)))
    (when-not (re-find #"enabledComponents:\s+local\.photoframe\.Home"
                       (or (packages/read-frame device (str "dumpsys package " package)) ""))
      (frame/fail "The app is not a start screen. Frameo stays active."))
    (packages/disable (get-in frame/config [:groups "frameo"]))
    (packages/read-frame device "am start -a android.intent.action.MAIN -c android.intent.category.HOME")
    (Thread/sleep 4000)
    (if (str/includes? (or (packages/read-frame device "dumpsys window windows | grep mCurrentFocus") "") package)
      (println "OK: this app is the start screen.")
      (do (packages/enable (get-in frame/config [:groups "frameo"]))
          (frame/fail "The app did not open as the start screen. Frameo is active again.")))))

(defn home-undo
  "Enable Frameo, and make it the start screen again."
  []
  (packages/enable (get-in frame/config [:groups "frameo"]))
  (println (packages/read-frame (packages/serial) (str "pm disable " home-component))))

(defn uninstall
  "Enable Frameo first, so that the frame always has a start screen."
  []
  (home-undo)
  (p/shell "adb" "-s" (packages/serial) "uninstall" package))

(defn check! [label ok?]
  (println (if ok? "PASS" "FAIL") label)
  (when-not ok? (frame/fail "The test stopped.")))

(defn test-page
  "Test the upload page over USB. A session must be on: touch the frame, then touch Add photos."
  []
  (let [device (packages/serial)
        prefs (packages/read-frame device (str "cat /data/data/" package "/shared_prefs/session.xml"))
        pin (second (re-find #"name=\"pin\">(\d{6})<" (or prefs "")))
        _ (when-not pin (frame/fail "No session is on. On the frame, touch the screen, then touch Add photos."))
        port (str/trim (:out (p/shell {:out :string} "adb" "-s" device "forward" "tcp:0" "tcp:8080")))
        url #(str "http://127.0.0.1:" port %)
        client (http/client {:follow-redirects :never})
        ask (fn [method path options]
              (http/request (merge {:client client :uri (url path) :method method :throw false} options)))
        image (fs/file (fs/create-temp-dir) "upload.jpg")]
    (try
      (check! "the page needs a PIN" (= 403 (:status (ask :get "/photos" {}))))
      (check! "a wrong PIN gives no access" (nil? (get-in (ask :get (str "/?pin=" (if (= pin "000000") "111111" "000000")) {}) [:headers "set-cookie"])))
      (let [cookie (first (str/split (get-in (ask :get (str "/?pin=" pin) {}) [:headers "set-cookie"]) #";"))
            auth {"Cookie" cookie}
            post (assoc auth "X-Frame" "1")
            names #(set (:photos (json/parse-string (:body (ask :get "/photos" {:headers auth})) true)))
            before (names)]
        (check! "the page opens with the PIN" (str/includes? (:body (ask :get "/" {:headers auth})) "Choose photos"))
        (p/shell "magick" "-size" "3000x2000" "gradient:#5B2EFF-#F3EFE8" "-set" "comment" "SECRET-METADATA" (str image))
        (check! "a request without the page header fails" (= 404 (:status (ask :post "/photo?name=x.jpg" {:headers auth :body image}))))
        (check! "a file that is not a photo fails" (= 415 (:status (ask :post "/photo?name=x.jpg" {:headers post :body "not a photo"}))))
        (let [reply (ask :post "/photo?name=../../Test%20Upload.jpg" {:headers post :body image})
              saved (:name (json/parse-string (:body reply) true))
              copy (fs/file (fs/parent image) "copy.jpg")]
          (check! "an upload is saved" (= 201 (:status reply)))
          (check! "the name has no path" (boolean (re-matches #"[a-z0-9-]+\.jpg" saved)))
          (check! "the list shows the new photo only" (= (conj before saved) (names)))
          (check! "the page can show it" (= 200 (:status (ask :get (str "/thumb?name=" saved) {:headers auth}))))
          (p/shell {:out :string} "adb" "-s" device "pull" (str "/sdcard/DCIM/" saved) (str copy))
          (check! "the size fits the screen" (= "1200x800" (:out (p/shell {:out :string} "magick" "identify" "-format" "%wx%h" (str copy)))))
          (check! "the metadata is gone" (not (str/includes? (slurp copy :encoding "ISO-8859-1") "SECRET-METADATA")))
          (check! "a path outside DCIM fails" (= 404 (:status (ask :post "/delete?name=../Download" {:headers post}))))
          (check! "delete works" (= 200 (:status (ask :post (str "/delete?name=" saved) {:headers post}))))
          (check! "all other photos stay" (= before (names)))))
      (println "OK: the upload page works.")
      (finally (p/shell "adb" "-s" device "forward" "--remove" (str "tcp:" port))))))

(when (= *file* (System/getProperty "babashka.file"))
  (if-let [action ({"build" build! "install" install "open" open "uninstall" uninstall "test" test-page
                    "home" home "home-undo" home-undo}
                   (first *command-line-args*))]
    (action)
    (frame/fail "Usage: bb scripts/app.clj build|install|open|home|home-undo|uninstall|test")))
