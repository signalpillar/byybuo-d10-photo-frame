#!/usr/bin/env bb
(ns frame-test
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.test :refer [deftest is run-tests]]))

(def here (fs/parent (fs/absolutize *file*)))
(load-file (str (fs/path here ".." "scripts" "frame.clj")))
(def fixtures (edn/read-string (slurp (fs/file here "fixtures.edn"))))

(deftest usb (is (= [{:id "1782:4001" :name "D10"}] (frame/parse-usb (:ioreg fixtures)))))

(deftest adb (is (= [{:serial "ABC123" :state "unauthorized"} {:serial "DEF456" :state "device"}]
                    (frame/parse-adb (:adb fixtures)))))

(deftest outputs
  (doseq [[output expected] (:outputs fixtures)]
    (is (= expected (frame/classify output)) (pr-str output))))

(deftest verdicts
  (let [clean (zipmap (map first (:indicators frame/config)) (repeat :not-found))]
    (is (= :no-known-indicators (frame/verdict clean)))
    (is (= :adware-indicators-found (frame/verdict (assoc clean :loader-folder :found :su-binary :unknown))))
    (is (= :other-risks-found (frame/verdict (assoc clean :su-binary :found))))
    (is (= :incomplete (frame/verdict (assoc clean :loader-package :unknown))))))

(let [{:keys [fail error]} (run-tests 'frame-test)]
  (System/exit (if (zero? (+ fail error)) 0 1)))
