#!/usr/bin/env bb
(ns frame
  "Read-only checks for a Byybuo D10 photo frame."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.edn :as edn]
            [clojure.pprint :as pprint]
            [clojure.string :as str]))

(def root (fs/parent (fs/parent (fs/absolutize *file*))))
(def config (edn/read-string (slurp (fs/file root "config.edn"))))
(def done-marker "__done__")

;; ---- Parsers. These have no side effects, and `test/` covers them. ----

(defn parse-usb
  "Return the USB devices in the text output of ioreg."
  [text]
  (->> (str/split text #"\+-o ")
       (keep (fn [block]
               (let [number (fn [k] (some-> (re-find (re-pattern (str "\"" k "\" = (\\d+)")) block)
                                            second parse-long))
                     vendor (number "idVendor")
                     product (number "idProduct")]
                 (when (and vendor product)
                   {:id (format "%04x:%04x" vendor product)
                    :name (second (re-find #"\"USB Product Name\" = \"([^\"]*)\"" block))}))))
       distinct vec))

(defn parse-adb
  "Return the devices in the output of `adb devices -l`."
  [text]
  (->> (str/split-lines text)
       (keep #(re-find #"^(\S+)\s+(device|unauthorized|offline|recovery|sideload|no permissions)\b" %))
       (mapv (fn [[_ serial state]] {:serial serial :state state}))))

(defn classify
  "Return :found, :not-found or :unknown for the output of one indicator command.
  Without the end marker the command did not finish, so the result is :unknown."
  [output]
  (let [finished? (str/includes? (or output "") done-marker)
        body (str/trim (str/replace (or output "") done-marker ""))]
    (cond
      (not finished?) :unknown
      (re-find #"(?i)no such file" body) :not-found
      (re-find #"(?i)permission denied|not found|can't find|^error" body) :unknown
      (str/blank? body) :not-found
      :else :found)))

(defn verdict [results]
  (let [states (vals results)
        loader (map results [:loader-package :loader-folder :loader-process :loader-alarm])]
    (cond
      (some #{:found} loader) :adware-indicators-found
      (some #{:unknown} states) :incomplete
      (some #{:found} states) :other-risks-found
      :else :no-known-indicators)))

(def verdict-text
  {:adware-indicators-found "Strong evidence of the reported adware loader. Keep the frame off every network."
   :other-risks-found "The loader was not found, but other reported risks are present. Keep the frame off every network."
   :incomplete "Some checks did not finish. There is no conclusion."
   :no-known-indicators "No reported indicator was found. This is not proof of safety."})

;; ---- Commands on the Mac and on the frame. ----

(defn run
  "Run a command with a time limit. Return its output, or nil after a timeout."
  [& args]
  (let [proc (p/process args {:out :string :err :out :in ""})
        result (deref proc (:command-timeout-ms config) nil)]
    (if result (:out result) (do (p/destroy-tree proc) nil))))

(defn usb-devices [] (parse-usb (or (run "ioreg" "-p" "IOUSB" "-l" "-w0") "")))
(defn adb-devices [] (parse-adb (or (run "adb" "devices" "-l") "")))
(defn on-frame [serial command]
  (run "adb" "-s" serial "shell" (str command "; echo " done-marker)))
(defn clean [output] (some-> output (str/replace done-marker "") str/trim))
(defn stamp [] (.format (java.time.LocalDateTime/now)
                        (java.time.format.DateTimeFormatter/ofPattern "yyyyMMdd-HHmmss")))

(defn describe-usb [{:keys [id name]}]
  (str id " " (or name "(no name)")
       (when-let [known (get-in config [:usb-ids id])] (str " - reported D10 mode: " known))))

(defn fail [message]
  (binding [*out* *err*] (println message))
  (System/exit 1))

(defn doctor []
  (let [version (or (run "adb" "version") "")]
    (println (str/trim version))
    (when-not (str/includes? version (str "Version " (:adb-version config) "-"))
      (fail (str "adb is not version " (:adb-version config) ". Run: runme run tools")))
    (println "OK: adb matches the pinned version.")))

(defn status []
  (let [usb (usb-devices) adb (adb-devices)]
    (println "USB devices:")
    (if (seq usb) (run! #(println " " (describe-usb %)) usb) (println "  none"))
    (println "ADB devices:")
    (if (seq adb) (run! #(println " " (:state %)) adb) (println "  none"))))

(defn check-device [serial]
  (println "Run the read-only checks.")
  (let [collect (fn [commands] (mapv (fn [[k command]] [k command (on-frame serial command)]) commands))
        facts (collect (:facts config))
        raw (collect (:indicators config))
        results (into {} (map (fn [[k _ out]] [k (classify out)]) raw))
        outcome (verdict results)
        file (fs/file root "reports" (str "check-" (stamp) ".edn"))]
    (doseq [[k _ out] facts] (println (format "  %-16s %s" (name k) (or (clean out) "unknown"))))
    (doseq [[k _ _] raw] (println (format "  %-16s %s" (name k) (name (results k)))))
    (println (verdict-text outcome))
    (fs/create-dirs (fs/parent file))
    (spit file (with-out-str
                 (pprint/pprint {:serial serial :verdict outcome :results results
                                 :facts facts :indicators raw
                                 :packages (on-frame serial (:packages config))})))
    (println "Report:" (str file))))

(defn ready-serial []
  (let [ready (filter #(= "device" (:state %)) (adb-devices))]
    (case (count ready)
      0 nil
      1 (:serial (first ready))
      (fail "More than one ADB device is ready. Disconnect the other devices."))))

(defn check []
  (if-let [serial (ready-serial)]
    (check-device serial)
    (fail "No ADB device is ready. Run: runme run watch")))

(defn watch
  "Print each USB or ADB change. Run the checks when ADB becomes ready."
  []
  (println (str "Restart the frame now. Watch for " (:watch-seconds config) " seconds."))
  (let [start (System/currentTimeMillis)
        elapsed #(/ (- (System/currentTimeMillis) start) 1000.0)]
    (loop [previous nil]
      (let [usb (usb-devices)
            adb (adb-devices)
            now [usb (mapv :state adb)]]
        (when (not= now previous)
          (println (format "%6.1fs USB: %s | ADB: %s" (elapsed)
                           (if (seq usb) (str/join ", " (map describe-usb usb)) "none")
                           (if (seq adb) (str/join ", " (map :state adb)) "none"))))
        (cond
          (some #(= "device" (:state %)) adb) (check)
          (< (elapsed) (:watch-seconds config)) (do (Thread/sleep (:poll-ms config)) (recur now))
          :else (println "ADB did not become ready."))))))

(defn sha256 [file]
  (let [digest (.digest (java.security.MessageDigest/getInstance "SHA-256") (fs/read-all-bytes file))]
    (apply str (map #(format "%02x" %) digest))))

(defn loader
  "Copy the loader APK from the frame and compare its hash. Do not install or run it."
  []
  (let [serial (or (ready-serial) (fail "No ADB device is ready. Run: runme run watch"))
        {:keys [path] expected :sha256} (:loader config)
        target (fs/file root "pulled" (str "loader-" (stamp) ".apk"))]
    (fs/create-dirs (fs/parent target))
    (println (str/trim (or (run "adb" "-s" serial "pull" path (str target)) "The copy timed out.")))
    (when-not (fs/exists? target) (fail "There is no file to compare."))
    (let [actual (sha256 target)]
      (println "SHA-256:" actual)
      (println (if (= actual expected)
                 "MATCH: this is the reported adware loader."
                 "NO MATCH: the file differs from the reported loader. This is not proof of safety.")))))

(def commands {"doctor" doctor "status" status "watch" watch "check" check "loader" loader})

(when (= *file* (System/getProperty "babashka.file"))
  (if-let [command (commands (first *command-line-args*))]
    (command)
    (fail (str "Usage: bb scripts/frame.clj " (str/join "|" (keys commands))))))
