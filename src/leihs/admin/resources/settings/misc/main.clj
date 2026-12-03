(ns leihs.admin.resources.settings.misc.main
  (:require
   [honey.sql :refer [format] :rename {format sql-format}]
   [honey.sql.helpers :as sql]
   [leihs.admin.paths :refer [path]]
   [leihs.admin.utils.jdbc :as utils-jdbc]
   [next.jdbc.sql :refer [query] :rename {query jdbc-query}]
   [taoensso.timbre :refer [debug]]))

(defn get-misc-settings [{tx :tx}]
  {:body (-> (sql/select :*)
             (sql/from :settings)
             sql-format
             (->> (jdbc-query tx) first)
             (or (throw (ex-info "misc-settings not found" {:status 404})))
             (dissoc :id))})

(defn- validate-time-zone! [tx data]
  (when (contains? data :time_zone)
    (let [tz (:time_zone data)]
      (when-not (-> (sql/select 1)
                    (sql/from :pg_timezone_names)
                    (sql/where [:= :name tz])
                    sql-format
                    (->> (jdbc-query tx))
                    seq)
        (throw (ex-info (str "Invalid time zone: " tz
                             ". Use an IANA name, e.g. Europe/Zurich.")
                        {:status 422}))))))

(defn upsert [{tx :tx data :body :as request}]
  (validate-time-zone! tx data)
  (-> data
      (dissoc :updated_at :created_at)
      (->> (utils-jdbc/insert-or-update! tx :settings ["id = 0"])))
  (-> (get-misc-settings request) (assoc :status 200)))

(defn routes [request]
  (case (:request-method request)
    :get (get-misc-settings request)
    :patch (upsert request)
    :put (upsert request)))

;#### debug ###################################################################

;(debug/debug-ns *ns*)
