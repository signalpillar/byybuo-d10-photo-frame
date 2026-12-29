#!/usr/bin/env bb
(ns hotspot
  "Test if the frame can make its own Wi-Fi network. The network stops after a short time."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [frame]
            [packages]
            [wifi]))

(def build (fs/file frame/root "build"))
(def jar (fs/file build "hotspot.jar"))
(def password-file (fs/file frame/root "reports" "hotspot.edn"))

(defn compile! []
  (let [{:keys [sdk build-tools platform]} (:android frame/config)
        home (str/trim (:out (p/shell {:out :string} "mise" "where" sdk)))
        android-jar (str home "/platforms/" platform "/android.jar")
        classes (fs/file build "classes")]
    (fs/create-dirs classes)
    (p/shell "javac" "-Xlint:-options" "-source" "8" "-target" "8" "-cp" android-jar "-d" (str classes)
             (str (fs/file frame/root "android" "Hotspot.java")))
    (p/shell (str home "/build-tools/" build-tools "/d8") "--min-api" "23" "--lib" android-jar
             "--output" (str jar) (str (fs/file classes "Hotspot.class")))
    (println "OK: built" (str jar))))

(defn password
  "Return the saved password, or make a random one."
  []
  (when-not (fs/exists? password-file)
    (let [random (java.security.SecureRandom.)
          letters "abcdefghjkmnpqrstuvwxyz23456789"]
      (fs/create-dirs (fs/parent password-file))
      (spit password-file (pr-str {:password (apply str (repeatedly 16 #(nth letters (.nextInt random (count letters)))))}))))
  (:password (edn/read-string (slurp password-file))))

(defn run-test []
  (when-not (fs/exists? jar) (compile!))
  (let [{:keys [ssid seconds]} (:hotspot frame/config)
        device (packages/serial)
        remote "/data/local/tmp/hotspot.jar"]
    (when-not (wifi/off? (wifi/state device)) (frame/fail "Wi-Fi is on. Run: runme run wifi-disable"))
    (p/shell {:out :string} "adb" "-s" device "push" (str jar) remote)
    (println "Network:" ssid "for" seconds "seconds")
    (let [test (p/process {:in "" :out :inherit :err :inherit} "adb" "-s" device "shell"
                          (format "CLASSPATH=%s app_process /system/bin Hotspot %s %s %d" remote ssid (password) seconds))]
      (Thread/sleep (long (* 1000 (/ seconds 2))))
      (println (packages/read-frame device "ip -4 addr show wlan0; ps | grep -E 'hostapd|dnsmasq'; echo 'Default route:'; ip route show table 0 | grep default"))
      (Thread/sleep (long (* 1000 (- (/ seconds 2) 5))))
      (println "Connected devices:" (or (packages/read-frame device "grep -c wlan0 /proc/net/arp") "unknown"))
      @test)
    (packages/read-frame device (str "rm " remote))
    ;; Android can turn normal Wi-Fi on again after the network stops.
    (wifi/disable)))

(when (= *file* (System/getProperty "babashka.file"))
  (case (first *command-line-args*)
    "build" (compile!)
    "password" (println (password))
    "test" (run-test)
    (frame/fail "Usage: bb scripts/hotspot.clj build|password|test")))
