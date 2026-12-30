require "spec_helper"

# What the API accepts as values and as names of attributes. A value is
# text, a number, true or false, an id, as the attribute asks for; the names
# of attributes are the known ones. Anything else is refused, or it is used
# as the text it is; it never becomes part of a statement.
feature "Values and names of attributes in API requests", type: :feature do
  let :http_client do
    plain_faraday_client
  end

  let(:object_value) { {raw: "(select 'x')"} }

  before :each do
    @admin = FactoryBot.create :system_admin
    @api_token = FactoryBot.create :system_admin_api_token, user_id: @admin.id
    http_client.headers["Authorization"] = "Token #{@api_token.token_secret}"
    http_client.headers["Content-Type"] = "application/json"
    @pool = FactoryBot.create :inventory_pool
  end

  def expect_refused(resp)
    expect(resp.status).to be_between(400, 499)
    expect(resp.body.to_s).not_to match(/ERROR|syntax|PSQL/)
  end

  context "settings" do
    scenario "misc: a name which is not the name of an attribute is refused" do
      before = database[:settings].first
      resp = http_client.patch "/admin/settings/misc/",
        {"local_currency_string = 'XXX', documentation_link" => "x"}.to_json
      expect_refused resp
      expect(database[:settings].first).to be == before

      resp = http_client.patch "/admin/settings/misc/",
        {local_currency_string: "CHF"}.to_json
      expect(resp.status).to be == 200
      expect(database[:settings].first[:local_currency_string]).to be == "CHF"
    end

    scenario "smtp: a name which is not the name of an attribute is refused" do
      before = database[:smtp_settings].first
      resp = http_client.patch "/admin/settings/smtp/",
        {"port = 1, domain" => "x"}.to_json
      expect_refused resp
      expect(database[:smtp_settings].first).to be == before
    end

    scenario "languages: default and active are true or false" do
      before = database[:languages].order(:locale).all
      locale = before.first[:locale]
      [object_value, "true", 1].each do |value|
        resp = http_client.put "/admin/settings/languages/",
          {locale => {active: value}}.to_json
        expect_refused resp
      end
      expect(database[:languages].order(:locale).all).to be == before

      resp = http_client.put "/admin/settings/languages/",
        {locale => {active: false}}.to_json
      expect(resp.status).to be == 200
      expect(database[:languages].where(locale: locale).first[:active]).to be false
    end
  end

  context "API tokens of a user" do
    scenario "create: the description is text and the scopes are true or false" do
      tokens = database[:api_tokens].count
      [{description: object_value}, {scope_read: object_value},
        {scope_write: "true"}].each do |data|
        expect_refused http_client.post("/admin/users/#{@admin.id}/api-tokens/", data.to_json)
      end
      expect(database[:api_tokens].count).to be == tokens

      resp = http_client.post "/admin/users/#{@admin.id}/api-tokens/",
        {description: "A token", scope_read: true}.to_json
      expect(resp.status).to be == 200
      expect(resp.body["description"]).to be == "A token"
    end

    scenario "patch: only the description, the expiration and the scopes change" do
      other = FactoryBot.create :user
      token = database[:api_tokens].where(user_id: @admin.id).first
      url = "/admin/users/#{@admin.id}/api-tokens/#{token[:id]}"

      expect_refused http_client.patch(url, {description: object_value}.to_json)

      resp = http_client.patch url,
        {description: "Changed", user_id: other.id, token_part: "xxxxx"}.to_json
      expect(resp.status).to be == 204
      after = database[:api_tokens].where(id: token[:id]).first
      expect(after[:description]).to be == "Changed"
      expect(after[:user_id]).to be == token[:user_id]
      expect(after[:token_part]).to be == token[:token_part]
      expect(after[:token_hash]).to be == token[:token_hash]
    end
  end

  context "an inventory pool" do
    scenario "holidays: only the attributes of a holiday are stored" do
      resp = http_client.patch "/admin/inventory-pools/#{@pool.id}/holidays",
        [{:inventory_pool_id => @pool.id, :name => "A holiday",
          :start_date => "2030-01-01", :end_date => "2030-01-02",
          "name) VALUES ('x'); --" => "x", :foo => "bar"}].to_json
      expect(resp.status).to be == 204
      holidays = database[:holidays].where(inventory_pool_id: @pool.id).all
      expect(holidays.map { |h| h[:name] }).to be == ["A holiday"]
    end

    scenario "delegations: the responsible user is given by an id or an e-mail address" do
      users = database[:users].count
      [{raw: "'x@'"}, ["a@example.com"], 5].each do |responsible|
        resp = http_client.post "/admin/inventory-pools/#{@pool.id}/delegations/",
          {name: "A delegation", responsible_user_id: responsible, pool_protected: true}.to_json
        expect_refused resp
      end
      expect(database[:users].count).to be == users

      resp = http_client.post "/admin/inventory-pools/#{@pool.id}/delegations/",
        {name: "A delegation", responsible_user_id: @admin.email, pool_protected: true}.to_json
      expect(resp.status).to be == 201
    end
  end

  context "filters of lists" do
    scenario "an object as value of a filter is the text it was sent as" do
      object = CGI.escape(object_value.to_json)
      [
        "/admin/audited/changes/?table=#{object}",
        "/admin/audited/changes/?tg-op=#{object}",
        "/admin/audited/requests/?txid=#{object}",
        "/admin/settings/smtp/emails?template=#{object}"
      ].each do |url|
        resp = http_client.get url
        expect(resp.status).to(be == 200, "#{url} -> #{resp.status}")
        expect(resp.body.to_s).not_to match(/ERROR|syntax|PSQL/)
      end
    end

    scenario "users of an authentication system: e-mail addresses are text" do
      system = FactoryBot.create :authentication_system, id: "test"
      user = FactoryBot.create :user, email: "user@example.com"
      url = "/admin/system/authentication-systems/#{system.id}/users/"

      resp = http_client.put url, {emails: [object_value, 5, user.email]}.to_json
      expect(resp.status).to be < 500
      expect(resp.body.to_s).not_to match(/ERROR|syntax|PSQL/)

      resp = http_client.put url, {emails: [user.email]}.to_json
      expect(resp.status).to be == 200
      expect(database[:authentication_systems_users]
        .where(authentication_system_id: "test").map { |r| r[:user_id] })
        .to be == [user.id]
    end
  end
end
