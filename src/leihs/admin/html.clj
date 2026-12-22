(ns leihs.admin.html
  (:require
   [hiccup.page :refer [html5 include-js]]
   [leihs.admin.state :refer [state*]]
   [leihs.core.http-cache-buster2 :as cache-buster]
   [leihs.core.instance-banner :as instance-banner]
   [leihs.core.json :refer [to-json]]
   [leihs.core.remote-navbar.shared :refer [navbar-props]]
   [leihs.core.url.core :as url]))

(defn include-site-css []
  (hiccup.page/include-css
   (cache-buster/cache-busted-path "/admin/ui/admin-ui.css")))

(defn head [request]
  (let [settings (:settings request)]
    [:head
     [:meta {:charset "utf-8"}]
     [:meta {:name "viewport"
             :content "width=device-width, initial-scale=1, shrink-to-fit=no"}]
     (instance-banner/head settings)
     (when (instance-banner/text settings)
       [:title (instance-banner/title settings "Leihs Admin")])
     [:style "ol.breadcrumb.leihs-nav-right:empty {display: none}"]
     (include-site-css)]))

(defn navbar-attribute [request]
  (let [navbar (navbar-props request {:admin false})]
    (-> navbar to-json url/encode)))

(defn body-attributes [request]
  {:data-user (some-> (:authenticated-entity request) to-json url/encode)
   :data-server-state (some-> @state*
                              (assoc :settings
                                     (-> request :settings
                                         (select-keys [:external_base_url])))
                              to-json url/encode)
   :data-navbar (navbar-attribute request)})

(defn not-found-handler [request]
  {:status 404
   :headers {"Content-Type" "text/html"}
   :body (html5
          (head request)
          [:body
           (body-attributes request)
           (instance-banner/banner (:settings request))
           [:div.container-fluid
            [:h1.text-danger "Error 404 - Not Found"]]])})

(defn html-handler [request]
  {:headers {"Content-Type" "text/html"}
   :body (html5
          (head request)
          [:body (body-attributes request)
           (instance-banner/banner (:settings request))
           [:div
            [:div#app
             [:div.container-fluid.alert.alert-warning
              [:h1 "Leihs Admin2"]
              [:p "This application requires Javascript."]]]]
           (hiccup.page/include-js
            (cache-buster/cache-busted-path "/admin/js/main.js"))])})

;#### debug ###################################################################
;(debug/debug-ns *ns*)
