#!/usr/bin/env bb
(ns packages
  "Disable or enable a group of packages from config.edn. This does not change /system."
  (:require [backup]
            [clojure.string :as str]
            [frame]))

(defn serial [] (or (frame/ready-serial) (frame/fail "No ADB device is ready. Run: runme run watch")))

(defn read-frame
  "Return the output of a command, or nil if the command did not finish."
  [device command]
  (let [out (frame/on-frame device command)]
    (when (str/includes? (or out "") frame/done-marker) (frame/clean out))))

(defn disabled-packages [text]
  (when text (set (map second (re-seq #"(?m)^package:(\S+)" text)))))

(defn process-names [text]
  (when text (mapv #(last (str/split % #"\s+")) (remove str/blank? (str/split-lines text)))))

(defn off?
  "Return true if all packages are disabled and no process runs. Nil means unknown."
  [group disabled processes]
  (and (some? disabled) (every? disabled (:packages group)) (= [] processes)))

(defn status [group]
  (let [device (serial)
        disabled (disabled-packages (read-frame device "pm list packages -d"))
        processes (process-names (read-frame device (str "ps | grep -E '" (:processes group) "'")))]
    (doseq [package (:packages group)]
      (println (str package ":") (cond (nil? disabled) "unknown" (disabled package) "disabled" :else "enabled")))
    (println "Processes:" (cond (nil? processes) "unknown" (empty? processes) "none" :else (str/join ", " processes)))
    (if (off? group disabled processes)
      (println "OK: all packages are disabled, and none of them runs.")
      (frame/fail "The packages are not confirmed as disabled."))))

;; Android writes the package state to this file some seconds after the change.
(def settings-file "/data/system/users/0/package-restrictions.xml")

(defn saved?
  "Return true if the settings file shows the package as disabled by the user (state 3)."
  [text package]
  (boolean (some #(and (str/includes? % (str "name=\"" package "\"")) (str/includes? % "enabled=\"3\""))
                 (str/split-lines (or text "")))))

(defn wait-until-saved [device packages]
  (loop [tries 30]
    (let [text (frame/on-frame device (str "cat " settings-file))]
      (cond
        (every? #(saved? text %) packages)
        (do (frame/on-frame device "sync") (println "OK: the setting is on disk."))
        (zero? tries) (frame/fail "The setting is not on disk. Do not restart the frame.")
        :else (do (Thread/sleep 1000) (recur (dec tries)))))))

(defn disable [{:keys [packages] :as group}]
  (backup/verify)
  (let [device (serial)]
    (doseq [package packages]
      (println (frame/clean (frame/on-frame device (str "pm disable-user --user 0 " package))))
      (frame/on-frame device (str "am force-stop " package)))
    (wait-until-saved device packages)
    (status group)))

(defn enable [{:keys [packages]}]
  (doseq [package packages]
    (println (frame/clean (frame/on-frame (serial) (str "pm enable --user 0 " package))))))

(when (= *file* (System/getProperty "babashka.file"))
  (let [[command name] *command-line-args*
        group (get-in frame/config [:groups name])
        action ({"status" status "disable" disable "enable" enable} command)]
    (if (and group action)
      (action group)
      (frame/fail (str "Usage: bb scripts/packages.clj status|disable|enable "
                       (str/join "|" (keys (:groups frame/config))))))))
