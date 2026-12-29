#!/usr/bin/env bb
(ns backup
  "Copy the system partitions from the frame to the Mac. This only reads from the frame."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.edn :as edn]
            [clojure.pprint :as pprint]
            [clojure.string :as str]
            [frame]))

(def folder (fs/file frame/root "backup"))
(def manifest-file (fs/file folder "manifest.edn"))

(defn manifest [] (if (fs/exists? manifest-file) (edn/read-string (slurp manifest-file)) {}))
(defn save! [entries] (spit manifest-file (with-out-str (pprint/pprint entries))))

(defn shell
  "Run a command on the frame without a time limit. Return its output."
  [serial command]
  (str/trim (:out (p/shell {:out :string :err :string :in ""} "adb" "-s" serial "shell" command))))

(defn parse-partitions
  "Return partition names and sizes in bytes from by-name links and /proc/partitions."
  [links partitions]
  (let [size (into {} (for [[_ kb device] (re-seq #"(?m)^\s*\d+\s+\d+\s+(\d+)\s+(\S+)\s*$" partitions)]
                        [device (* 1024 (parse-long kb))]))]
    (vec (for [[_ name device] (re-seq #"(\S+) -> /dev/block/(\S+)" links)]
           {:name name :device device :bytes (size device)}))))

(defn items [serial]
  (let [partitions (shell serial "cat /proc/partitions")
        parsed (parse-partitions (shell serial "ls -l /dev/block/platform/*/by-name") partitions)
        disk (parse-long (second (re-find #"(\d+)\s+mmcblk0\s" (str partitions "\n"))))
        sectors (* 2 disk)
        image (fn [{:keys [name device bytes]}]
                {:file (str name ".img") :bytes bytes :read (str "cat /dev/block/" device)})
        table (fn [file skip n]
                {:file file :bytes (* 512 n)
                 :read (format "busybox dd if=/dev/block/mmcblk0 bs=512 skip=%d count=%d" skip n)})]
    (when (empty? parsed) (frame/fail "The frame returned no partition list."))
    (concat [(table "gpt-start.img" 0 34) (table "gpt-end.img" (- sectors 33) 33)]
            (map image [{:name "boot0" :device "mmcblk0boot0" :bytes 4194304}
                        {:name "boot1" :device "mmcblk0boot1" :bytes 4194304}])
            (map image (sort-by :bytes (remove #(= "userdata" (:name %)) parsed)))
            ;; The system image can differ in inode metadata between two reads.
            ;; This archive holds the same files and has a stable hash.
            [{:file "system-files.tar" :read "busybox tar -C / -cf - system"}])))

(defn hex [^java.security.MessageDigest digest]
  (apply str (map #(format "%02x" %) (.digest digest))))

(defn copy!
  "Stream a command from the frame to a file. Return the size and MD5 of the received data."
  [serial command target]
  (let [digest (java.security.MessageDigest/getInstance "MD5")
        part (fs/file (str target ".part"))
        proc (p/process {:in "" :err :inherit} "adb" "-s" serial "exec-out" (str command " 2>/dev/null"))]
    (with-open [in (java.security.DigestInputStream. (:out proc) digest)
                out (java.io.FileOutputStream. part)]
      (.transferTo in out))
    (when-not (zero? (:exit @proc)) (frame/fail "adb stopped before the copy was complete."))
    (fs/move part target {:replace-existing true})
    {:bytes (fs/size target) :md5 (hex digest)}))

(defn frame-md5 [serial command]
  (re-find #"^[0-9a-f]{32}" (shell serial (str command " 2>/dev/null | md5sum"))))

(defn backup []
  (let [serial (or (frame/ready-serial) (frame/fail "No ADB device is ready. Run: runme run watch"))]
    (fs/create-dirs folder)
    (doseq [{:keys [file read] expected :bytes} (items serial)]
      (if (and (= :verified (get-in (manifest) [file :state])) (fs/exists? (fs/file folder file)))
        (println (format "%-20s already verified" file))
        (let [{:keys [bytes md5]} (copy! serial read (fs/file folder file))
              state (cond (and expected (not= expected bytes)) :wrong-size
                          (= md5 (frame-md5 serial read)) :verified
                          :else :hash-differs)]
          (save! (assoc (manifest) file {:bytes bytes :md5 md5 :state state}))
          (println (format "%-20s %6.1f MB  %s" file (/ bytes 1e6) (name state))))))
    (println "Folder:" (str folder))))

(def required
  "Files that must be verified before a change to the frame."
  ["gpt-start.img" "gpt-end.img" "boot.img" "recovery.img" "system-files.tar"])

(defn problems
  "Return the required files that are missing, not verified, or changed on the Mac."
  [entries hash-of]
  (vec (remove (fn [file] (and (= :verified (get-in entries [file :state]))
                               (= (get-in entries [file :md5]) (hash-of file))))
               required)))

(defn file-md5 [file]
  (let [path (fs/file folder file)]
    (when (fs/exists? path)
      (let [digest (java.security.MessageDigest/getInstance "MD5")]
        (with-open [in (java.security.DigestInputStream. (java.io.FileInputStream. path) digest)]
          (.transferTo in (java.io.OutputStream/nullOutputStream)))
        (hex digest)))))

(defn verify []
  (let [bad (problems (manifest) file-md5)
        differs (sort (keep (fn [[file {:keys [state]}]] (when (not= :verified state) file)) (manifest)))]
    (when (seq differs) (println "Not identical in two reads:" (str/join ", " differs)))
    (when (seq bad) (frame/fail (str "The backup is not complete: " (str/join ", " bad))))
    (println "OK: all required files are verified.")))

(when (= *file* (System/getProperty "babashka.file"))
  (case (first *command-line-args*)
    "copy" (backup)
    "verify" (verify)
    (frame/fail "Usage: bb scripts/backup.clj copy|verify")))
