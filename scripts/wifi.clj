#!/usr/bin/env bb
(ns wifi
  "Turn Wi-Fi on the frame off or on, and show its state."
  (:require [clojure.string :as str]
            [frame]
            [packages]))

(defn parse-state
  "Return the Wi-Fi state. A nil value means that the frame gave no answer."
  [text]
  (when text
    {:setting (second (re-find #"setting=(\d+)" text))
     :radio (second (re-find #"Wi-Fi is (\w+)" text))
     :supplicant? (str/includes? text "/wpa_supplicant")}))

(defn off? [{:keys [setting radio supplicant?]}]
  (and (= "0" setting) (= "disabled" radio) (false? supplicant?)))

(defn state [device]
  (parse-state (packages/read-frame device
                "echo setting=$(settings get global wifi_on); dumpsys wifi | grep '^Wi-Fi is'; ps | grep wpa_supplicant")))

(defn status []
  (let [{:keys [setting radio supplicant?] :as current} (state (packages/serial))]
    (println "Saved setting:" (or setting "unknown"))
    (println "Radio:" (or radio "unknown"))
    (println "Wi-Fi service:" (case supplicant? true "runs" false "does not run" "unknown"))
    (if (off? current)
      (println "OK: Wi-Fi is off.")
      (frame/fail "Wi-Fi is not confirmed as off."))))

(defn disable []
  (let [device (packages/serial)]
    (frame/on-frame device "svc wifi disable")
    (loop [tries 15]
      (when (and (pos? tries) (not (off? (state device))))
        (Thread/sleep 1000)
        (recur (dec tries))))
    ;; Give Android time to write the setting before a restart.
    (Thread/sleep 5000)
    (frame/on-frame device "sync")
    (status)))

(defn enable []
  (frame/on-frame (packages/serial) "svc wifi enable")
  (println "Wi-Fi is on. Do not connect the frame to a network."))

(when (= *file* (System/getProperty "babashka.file"))
  (if-let [action ({"status" status "disable" disable "enable" enable} (first *command-line-args*))]
    (action)
    (frame/fail "Usage: bb scripts/wifi.clj status|disable|enable")))
