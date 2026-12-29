#!/usr/bin/env bb
(ns night-test
  "Compile the night rules on the Mac and test them."
  (:require [babashka.fs :as fs]
            [babashka.process :as p]))

(let [root (fs/parent (fs/parent (fs/absolutize *file*)))
      classes (str (fs/create-temp-dir))]
  (p/shell "javac" "-d" classes (str (fs/path root "android/app/src/Night.java")) (str (fs/path root "test/NightTest.java")))
  (p/shell "java" "-cp" classes "local.photoframe.NightTest"))
