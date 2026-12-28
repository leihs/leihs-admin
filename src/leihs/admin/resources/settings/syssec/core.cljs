(ns leihs.admin.resources.settings.syssec.core
  (:require
   [cljs.core.async :as async :refer [<! go]]
   [clojure.string :as string]
   [leihs.admin.common.form-components :as form-components]
   [leihs.admin.common.http-client.core :as http-client]
   [react-bootstrap :as react-bootstrap :refer [Col Form Row]]
   [reagent.core :as reagent]))

(defonce data* (reagent/atom nil))

(defn fetch []
  (go (reset! data*
              (some-> {:chan (async/chan)}
                      http-client/request
                      :chan <! http-client/filter-success! :body))))

(def banner-colors ["red" "orange" "green" "blue" "purple" "gray"])

(defn banner-color-component [data*]
  (let [color (or (:instance_banner_color @data*) "red")
        custom? (string/starts-with? color "#")
        set-color! #(swap! data* assoc :instance_banner_color %)]
    [:div.form-group
     [:label {:for :instance_banner_color}
      [:span [:strong "Instance Banner Color"]
       [:small " (" [:span.text-monospace "instance_banner_color"] ")"]]]
     [:select#instance_banner_color.custom-select
      {:value (if custom? "custom" color)
       :on-change #(let [v (-> % .-target .-value)]
                     (set-color! (if (= v "custom") "#c00000" v)))}
      (for [c banner-colors]
        ^{:key c} [:option {:value c} c])
      [:option {:value "custom"} "custom…"]]
     (when custom?
       [:input#instance_banner_color_hex.form-control.mt-2
        {:type :color
         :value color
         :on-change #(set-color! (-> % .-target .-value))}])]))

(defn form [action data*]
  [:> Form
   {:id "syssec-form"
    :on-submit (fn [e] (.preventDefault e) (action))}
   [:div
    [form-components/input-component data* [:external_base_url]
     :label "Base URL"]]
   [:> Row
    [:> Col {:md 9}
     [form-components/input-component data* [:instance_banner_text]
      :label "Instance Banner Text"
      :hint [:span (str "Shown as a banner on top of every page, e.g. "
                        "\"STAGING – NOT FOR PRODUCTIVE USE\". "
                        "Also prefixes page titles and asks search engines "
                        "not to index the instance.")]]]
    [:> Col {:md 3}
     [banner-color-component data*]]]

   [:> Row
    [:> Col
     [form-components/input-component data* [:sessions_max_lifetime_secs]
      :type :number]]
    [:> Col
     [form-components/checkbox-component data* [:sessions_force_secure]]]
    [:> Col
     [form-components/checkbox-component data* [:sessions_force_uniqueness]]]]

   [:> Row
    [:> Col
     [form-components/checkbox-component data* [:public_image_caching_enabled]
      :hint [:div
             [:p (str "Sets http-headers such that images are treated as public available resources. "
                      "This enables caching of the images at various stages. "
                      "It does not expose the images to crawlers since the listing of the images is not public! ")]
             [:p (str "We recommend leave this setting enabled as it generally improves user experience and lifts load from the application server. ")]]]]]])
