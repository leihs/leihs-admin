require "spec_helper"
require "pry"

# "Today" must come from settings.time_zone, not from the server's time zone.
# One of the two zones (26 h apart) always has a different date than the
# server.
feature "Today in the settings time zone", type: :feature do
  let(:zone) do
    ["Pacific/Kiritimati", "Etc/GMT+12"]
      .find { |z| Time.now.in_time_zone(z).to_date != Date.today }
  end
  let(:zone_today) { Time.now.in_time_zone(zone).to_date }

  let(:http_client) { plain_faraday_client }

  before :each do
    @admin = FactoryBot.create :admin
    @pool = FactoryBot.create :inventory_pool
    @user = FactoryBot.create :user
    database[:settings].update(time_zone: zone)
    api_token = FactoryBot.create :api_token, user_id: @admin.id,
      scope_admin_read: true, scope_admin_write: true
    http_client.headers["Authorization"] = "Token #{api_token.token_secret}"
  end

  def suspend_until(date)
    database[:suspensions].insert(
      user_id: @user.id,
      inventory_pool_id: @pool.id,
      suspended_until: date
    )
  end

  def suspension
    http_client
      .get("/admin/inventory-pools/#{@pool.id}/users/#{@user.id}/suspension")
      .body
  end

  def suspended_user_ids
    http_client
      .get("/admin/inventory-pools/#{@pool.id}/users/?suspension=suspended&role=any")
      .body["users"].map { |u| u["id"] }
  end

  scenario "suspension ending yesterday is not active" do
    suspend_until(zone_today - 1.day)
    expect(suspension).to eq({})
    expect(suspended_user_ids).not_to include @user.id
  end

  scenario "suspension ending today is active" do
    suspend_until(zone_today)
    expect(suspension["suspended_until"]).to eq zone_today.iso8601
    expect(suspended_user_ids).to include @user.id
  end

  def holiday_count(end_date)
    database[:holidays].insert(
      inventory_pool_id: @pool.id,
      name: "Holiday",
      start_date: end_date - 1.day,
      end_date: end_date
    )
    http_client.get("/admin/inventory-pools/#{@pool.id}/holidays").body.count
  end

  scenario "holiday ending yesterday is not listed" do
    expect(holiday_count(zone_today - 1.day)).to eq 0
  end

  scenario "holiday ending today is listed" do
    expect(holiday_count(zone_today)).to eq 1
  end
end
