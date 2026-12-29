#!/usr/bin/env bb
(ns procedure-test
  (:require [backup]
            [clock]
            [clojure.test :refer [deftest is run-tests]]
            [packages]
            [photos]
            [wifi]))

(deftest partitions
  (is (= [{:name "boot" :device "mmcblk0p16" :bytes 19922944}]
         (backup/parse-partitions "lrwxrwxrwx root root 2011-12-31 17:35 boot -> /dev/block/mmcblk0p16\r\n"
                                  " 179        1       5120 mmcblk0p1\r\n 179       16      19456 mmcblk0p16\r\n"))))

(deftest backup-gate
  (let [entries (zipmap backup/required (repeat {:md5 "a" :state :verified}))]
    (is (= [] (backup/problems entries (constantly "a"))))
    (is (= backup/required (backup/problems entries (constantly nil))) "missing files")
    (is (= backup/required (backup/problems entries (constantly "b"))) "changed files")
    (is (= ["boot.img"] (backup/problems (assoc-in entries ["boot.img" :state] :hash-differs) (constantly "a"))))))

(deftest group-state
  (let [group {:packages ["a" "b"]}]
    (is (packages/off? group #{"a" "b" "c"} []))
    (is (not (packages/off? group #{"a"} [])) "one package is enabled")
    (is (not (packages/off? group #{"a" "b"} ["a"])) "a process runs")
    (is (not (packages/off? group nil nil)) "no answer from the frame")))

(deftest parse-state
  (is (= #{"com.a" "com.b"} (packages/disabled-packages "package:com.a\r\npackage:com.b\r\n")))
  (is (= ["com.a"] (packages/process-names "u0_a1 2294 251 6252 25456 SyS b6d S com.a")))
  (is (= [] (packages/process-names ""))))

(deftest setting-saved
  (is (packages/saved? "<pkg name=\"com.a\" stopped=\"true\" enabled=\"3\" />" "com.a"))
  (is (not (packages/saved? "<pkg name=\"com.ab\" enabled=\"3\" />\n<pkg name=\"com.a\" />" "com.a")))
  (is (not (packages/saved? nil "com.a"))))

(deftest photo-names
  (is (= "my-photo-1-abcdef12.jpg" (photos/frame-name "/a/My Photo (1).JPEG" "abcdef1234")))
  (is (= "photo-abcdef12.jpg" (photos/frame-name "/a/фото.png" "abcdef1234"))))

(deftest wifi-state
  (is (wifi/off? (wifi/parse-state "setting=0\r\nWi-Fi is disabled\r\n")))
  (is (not (wifi/off? (wifi/parse-state "setting=2\nWi-Fi is enabled\nwifi 1 1 1 1 x b S /system/bin/wpa_supplicant\n"))))
  (is (not (wifi/off? (wifi/parse-state nil))) "no answer from the frame"))

(deftest saved-networks
  (is (= "a=1\nb=2\n" (wifi/remove-networks "a=1\nnetwork={\n\tssid=\"x\"\n\tkey_mgmt=NONE\n}\nb=2\n"))))

(deftest clock-state
  (let [state (clock/parse-state "epoch=1000 zone=Europe/London\r\n")]
    (is (clock/correct? state 1003 "Europe/London"))
    (is (not (clock/correct? state 1010 "Europe/London")))
    (is (not (clock/correct? state 1000 "Europe/Paris")))
    (is (not (clock/correct? (clock/parse-state nil) 1000 "Europe/London")) "no answer from the frame")))

(let [{:keys [fail error]} (run-tests 'procedure-test)]
  (System/exit (if (zero? (+ fail error)) 0 1)))
