(ns leihs.admin.resources.users.user.totp
  "The TOTP second factor of a user, see leihs.core.sign-in.totp. The secrets
  are encrypted by the my service and never read here."
  (:require
   [honey.sql :refer [format] :rename {format sql-format}]
   [honey.sql.helpers :as sql]
   [next.jdbc :as jdbc]))

(defn- totp-select [expr]
  (-> (sql/select expr)
      (sql/from :user_totps)
      (sql/where [:= :user_totps.user_id :users.id])))

(def user-selects
  "Status of the second factor, to be selected with the user."
  [[(totp-select [[:> :%count.* 0]]) :totp_exists]
   [(totp-select :user_totps.confirmed_at) :totp_confirmed_at]
   [(totp-select [[:case [:> :user_totps.locked_until [:now]] :user_totps.locked_until]])
    :totp_locked_until]])

(defn reset
  "E.g. after a lost phone: removes the second factor and signs the user out;
  the user sets TOTP up again on the next sign-in."
  [{{user-id :user-id} :route-params tx :tx}]
  (let [user-id (parse-uuid (str user-id))]
    (when-not (and user-id
                   (jdbc/execute-one! tx (-> (sql/select :id)
                                             (sql/from :users)
                                             (sql/where [:= :id user-id])
                                             sql-format)))
      (throw (ex-info "User not found" {:status 404})))
    (jdbc/execute-one! tx (-> (sql/delete-from :user_totps)
                              (sql/where [:= :user_id user-id])
                              sql-format))
    (jdbc/execute-one! tx (-> (sql/delete-from :user_sessions)
                              (sql/where [:= :user_id user-id])
                              sql-format))
    {:status 204}))

(defn routes [request]
  (case (:request-method request)
    :delete (reset request)))
