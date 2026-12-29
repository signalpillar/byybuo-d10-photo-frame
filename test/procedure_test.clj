#!/usr/bin/env bb
(ns procedure-test
  (:require [backup]
            [clojure.test :refer [deftest is run-tests]]
            [loader]
            [photos]))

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

(deftest loader-state
  (is (loader/safe? {:disabled? true :processes []}))
  (is (not (loader/safe? {:disabled? true :processes ["com.android.onego.w"]})))
  (is (not (loader/safe? {:disabled? false :processes []})))
  (is (not (loader/safe? {:disabled? nil :processes nil})) "no answer from the frame"))

(deftest loader-saved
  (is (loader/saved? "<pkg name=\"com.android.system.tracelog\" stopped=\"true\" enabled=\"3\" />"))
  (is (not (loader/saved? "<pkg name=\"com.other\" enabled=\"3\" />\n<pkg name=\"com.android.system.tracelog\" />")))
  (is (not (loader/saved? nil))))

(deftest photo-names
  (is (= "my-photo-1-abcdef12.jpg" (photos/frame-name "/a/My Photo (1).JPEG" "abcdef1234")))
  (is (= "photo-abcdef12.jpg" (photos/frame-name "/a/фото.png" "abcdef1234"))))

(let [{:keys [fail error]} (run-tests 'procedure-test)]
  (System/exit (if (zero? (+ fail error)) 0 1)))
