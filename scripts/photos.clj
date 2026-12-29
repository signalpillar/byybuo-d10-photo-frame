#!/usr/bin/env bb
(ns photos
  "Make small copies of photos, and copy them to the frame over USB."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]
            [clojure.string :as str]
            [frame]))

(def settings (:photos frame/config))
(def prepared (fs/file frame/root "prepared"))

(defn frame-name
  "Return a file name that is safe on the frame. The hash keeps equal names apart."
  [source hash]
  (let [stem (-> (fs/strip-ext (fs/file-name source)) str/lower-case
                 (str/replace #"[^a-z0-9]+" "-") (str/replace #"^-|-$" ""))]
    (str (if (str/blank? stem) "photo" stem) "-" (subs hash 0 8) ".jpg")))

(defn sources []
  (let [folder (fs/file frame/root (:source settings))]
    (sort (filter #(re-matches #"(?i)jpe?g|png|heic|webp" (or (fs/extension %) ""))
                  (when (fs/exists? folder) (filter fs/regular-file? (fs/glob folder "**")))))))

(defn prepare!
  "Write a smaller copy without metadata. The source file does not change."
  [source]
  (let [target (fs/file prepared (frame-name source (frame/sha256 source)))]
    (when-not (fs/exists? target)
      (fs/create-dirs prepared)
      (p/shell "magick" (str source "[0]") "-auto-orient" "-resize" (str (:size settings) ">")
               "-colorspace" "sRGB" "-background" "white" "-flatten" "-strip"
               "-quality" (str (:quality settings)) (str target)))
    target))

(defn local-md5 [file]
  (apply str (map #(format "%02x" %)
                  (.digest (java.security.MessageDigest/getInstance "MD5") (fs/read-all-bytes file)))))

(defn frame-md5 [serial path]
  (re-find #"^[0-9a-f]{32}" (or (frame/on-frame serial (str "md5sum " path)) "")))

(defn send! [serial file]
  (let [path (str (:target settings) "/" (fs/file-name file))
        same? #(= (local-md5 file) (frame-md5 serial path))]
    (if (same?)
      :already-there
      (do (frame/run "adb" "-s" serial "push" (str file) path)
          ;; This tells Android apps that there is a new photo.
          (frame/on-frame serial (str "am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file://" path))
          (if (same?) :copied :failed)))))

(defn send-all []
  (let [files (sources)
        _ (when (empty? files) (frame/fail (str "There are no photos in " (:source settings) "/.")))
        serial (or (frame/ready-serial) (frame/fail "No ADB device is ready. Run: runme run watch"))
        results (vec (for [source files
                           :let [file (prepare! source)
                                 result (send! serial file)]]
                       (do (println (format "%-14s %s (%d KB)" (name result) (fs/file-name file) (quot (fs/size file) 1024)))
                           result)))]
    (when (some #{:failed} results) (frame/fail "Some photos are not on the frame. Run the step again."))
    (println "OK: all" (count results) "photos are on the frame.")))

(when (= *file* (System/getProperty "babashka.file"))
  (case (first *command-line-args*)
    "send" (send-all)
    (frame/fail "Usage: bb scripts/photos.clj send")))
