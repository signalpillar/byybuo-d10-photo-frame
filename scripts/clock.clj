#!/usr/bin/env bb
(ns clock
  "Copy the time and the time zone from the Mac to the frame."
  (:require [frame]
            [packages]))

(def max-difference-seconds 5)

(defn parse-state [text]
  (when-let [[_ seconds zone] (re-find #"epoch=(\d+) zone=(\S*)" (or text ""))]
    {:seconds (parse-long seconds) :zone zone}))

(defn correct? [{:keys [seconds zone]} mac-seconds mac-zone]
  (boolean (and seconds (= zone mac-zone)
                (<= (abs (- seconds mac-seconds)) max-difference-seconds))))

(defn mac-zone [] (str (java.time.ZoneId/systemDefault)))
(defn mac-seconds [] (quot (System/currentTimeMillis) 1000))

(defn status []
  (let [device (packages/serial)
        text (packages/read-frame device
              "echo epoch=$(date +%s) zone=$(getprop persist.sys.timezone); date; echo hardware clock, UTC: $(cat /sys/class/rtc/rtc0/date /sys/class/rtc/rtc0/time)")]
    (println (or text "The frame gave no answer."))
    (if (correct? (parse-state text) (mac-seconds) (mac-zone))
      (println "OK: the time and the time zone match the Mac.")
      (frame/fail "The time or the time zone does not match the Mac."))))

(defn set-clock
  "Use the Android alarm service. Call 3 sets the time zone, and call 2 sets the time.
  These numbers are correct for Android 6.0 only."
  []
  (let [device (packages/serial)]
    (when-not (= "6.0" (packages/read-frame device "getprop ro.build.version.release"))
      (frame/fail "This step works only on Android 6.0."))
    (packages/read-frame device (str "service call alarm 3 s16 " (mac-zone)))
    (packages/read-frame device (str "service call alarm 2 i64 " (System/currentTimeMillis)))
    (status)))

(when (= *file* (System/getProperty "babashka.file"))
  (case (first *command-line-args*)
    "status" (status)
    "set" (set-clock)
    (frame/fail "Usage: bb scripts/clock.clj status|set")))
