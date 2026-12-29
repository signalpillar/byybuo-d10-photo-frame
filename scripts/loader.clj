#!/usr/bin/env bb
(ns loader
  "Disable or enable the adware loader package. This does not change /system."
  (:require [backup]
            [clojure.string :as str]
            [frame]))

(def package "com.android.system.tracelog")

(defn serial [] (or (frame/ready-serial) (frame/fail "No ADB device is ready. Run: runme run watch")))

(defn state
  "Return the package state and its processes. Both are nil if the command did not finish."
  [device]
  (let [read (fn [command]
               (let [out (frame/on-frame device command)]
                 (when (str/includes? (or out "") frame/done-marker) (frame/clean out))))
        disabled (read (str "pm list packages -d " package))
        processes (read "ps | grep -E 'tracelog|onego|gojia'")]
    {:disabled? (some-> disabled (str/includes? (str "package:" package)))
     :processes (when processes (mapv #(last (str/split % #"\s+")) (remove str/blank? (str/split-lines processes))))}))

(defn safe? [{:keys [disabled? processes]}] (and (true? disabled?) (= [] processes)))

(defn show [{:keys [disabled? processes] :as current}]
  (println "Package:" (case disabled? true "disabled" false "enabled" "unknown"))
  (println "Processes:" (cond (nil? processes) "unknown" (empty? processes) "none" :else (str/join ", " processes)))
  current)

(defn status []
  (if (safe? (show (state (serial))))
    (println "OK: the loader is disabled and does not run.")
    (frame/fail "The loader is not confirmed as disabled.")))

(defn disable []
  (backup/verify)
  (let [device (serial)]
    (println (frame/clean (frame/on-frame device (str "pm disable-user --user 0 " package))))
    (frame/on-frame device (str "am force-stop " package))
    (status)))

(defn enable []
  (println (frame/clean (frame/on-frame (serial) (str "pm enable --user 0 " package)))))

(when (= *file* (System/getProperty "babashka.file"))
  (case (first *command-line-args*)
    "status" (status)
    "disable" (disable)
    "enable" (enable)
    (frame/fail "Usage: bb scripts/loader.clj status|disable|enable")))
