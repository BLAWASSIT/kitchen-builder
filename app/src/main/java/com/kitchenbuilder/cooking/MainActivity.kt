package com.kitchenbuilder.cooking

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.kitchenbuilder.cooking.engine.Days
import com.kitchenbuilder.cooking.engine.Item
import com.kitchenbuilder.cooking.engine.StationKind

/** Home screen: play the next day, replay days, buy upgrades, remove ads. */
class MainActivity : Activity() {
    private lateinit var prefs: Prefs
    private lateinit var billing: Billing
    private lateinit var wallet: android.widget.TextView
    private lateinit var play: Button
    private lateinit var removeAds: Button
    private lateinit var privacy: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        billing = Billing(this, prefs) { refresh() }
        billing.connect()
        Ads.start(this)

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        col.padForSystemBars(dp(28), dp(20), dp(28), dp(20))
        col.addFull(LogoView(this), 0, 1f, 0)
        col.addFull(label(getString(R.string.app_name), 38f, R.color.text, bold = true), 8)
        col.addFull(label(getString(R.string.tagline), 16f, R.color.text_dim), 4)
        wallet = label("", 17f, R.color.text, bold = true)
        col.addFull(wallet, 14)
        play = kbButton("", R.style.KbButton_Primary) { GameActivity.start(this, prefs.unlocked) }
        col.addFull(play, 18)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(kbButton(getString(R.string.choose_day), R.style.KbButton) { chooseDay() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(10) })
        row.addView(kbButton(getString(R.string.upgrades), R.style.KbButton) { upgrades() },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        col.addFull(row, 12)
        removeAds = kbButton("", R.style.KbButton_Small) {
            if (!billing.buyRemoveAds(this)) Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
        }
        col.addFull(removeAds, 12)
        privacy = kbButton(getString(R.string.privacy_options), R.style.KbButton_Small) { Ads.showPrivacyOptions(this) }
        col.addFull(privacy, 8)
        setContentView(col)
        // Debug builds can jump straight to a day, for the emulator screenshots.
        if (BuildConfig.DEBUG && intent.hasExtra("debug_day")) {
            val d = intent.getIntExtra("debug_day", 1)
            if (d > prefs.unlocked) prefs.unlocked = d
            GameActivity.start(this, d)
        }
    }

    override fun onResume() { super.onResume(); refresh() }

    override fun onDestroy() { billing.close(); super.onDestroy() }

    private fun refresh() {
        wallet.text = getString(R.string.coins_stars, prefs.coins, prefs.totalStars())
        play.text = getString(R.string.play_day, prefs.unlocked)
        if (prefs.adsRemoved) {
            removeAds.text = getString(R.string.ads_removed); removeAds.isEnabled = false
        } else {
            removeAds.text = billing.price?.let { getString(R.string.remove_ads, it) } ?: getString(R.string.remove_ads_plain)
            removeAds.isEnabled = true
        }
        privacy.visibility = if (Ads.privacyOptionsRequired) View.VISIBLE else View.GONE
    }

    private fun chooseDay() {
        val grid = GridLayout(this).apply { columnCount = 5; setPadding(dp(12), dp(12), dp(12), dp(12)) }
        lateinit var dialog: AlertDialog
        for (d in 1..prefs.unlocked) {
            val s = prefs.stars(d)
            val b = kbButton("$d\n" + "★".repeat(s) + "☆".repeat(3 - s), R.style.KbButton_Small) { dialog.dismiss(); GameActivity.start(this, d) }
            b.textSize = 13f
            grid.addView(b, GridLayout.LayoutParams().apply { width = dp(58); height = dp(58); setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        dialog = AlertDialog.Builder(this).setTitle(R.string.choose_day).setView(ScrollView(this).apply { addView(grid) })
            .setNegativeButton(R.string.close, null).show()
    }

    private fun stationName(k: StationKind) = getString(when (k) {
        StationKind.GRILL -> R.string.s_grill; StationKind.TOASTER -> R.string.s_toaster; StationKind.FRIDGE -> R.string.s_fridge
        StationKind.PLATE -> R.string.s_plate; StationKind.FRYER -> R.string.s_fryer; StationKind.DRINKS -> R.string.s_drinks
        StationKind.DOUGH_TRAY -> R.string.s_dough; StationKind.OVEN -> R.string.s_oven; StationKind.RICE_COOKER -> R.string.s_rice
        StationKind.FISH_BOX -> R.string.s_fish; StationKind.TEA_POT -> R.string.s_tea; StationKind.COFFEE_MACHINE -> R.string.s_coffee
        StationKind.PASTRY_OVEN -> R.string.s_pastry; StationKind.STEAK_GRILL -> R.string.s_steak; StationKind.TRASH -> R.string.s_trash
    })

    private fun upgrades() {
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(8)) }
        fun rebuild() {
            list.removeAllViews()
            list.addFull(label(getString(R.string.coins_stars, prefs.coins, prefs.totalStars()), 17f, R.color.text, bold = true))
            list.addFull(label(getString(R.string.upgrade_help), 13f, R.color.text_dim), 4)
            val r = Days.restaurantOf(prefs.unlocked)
            val kinds = r.start.keys.filter { it.isCooker }
            for (k in kinds) {
                val lvl = prefs.level(k)
                list.addFull(label(getString(R.string.upgrade_row, stationName(k), lvl), 16f, R.color.text), 14)
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                if (lvl >= Prefs.MAX_LEVEL) {
                    row.addView(kbButton(getString(R.string.upgrade_max), R.style.KbButton_Small) {}.apply { isEnabled = false },
                        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                } else {
                    val cost = Prefs.upgradeCost(lvl)
                    row.addView(kbButton(getString(R.string.upgrade_buy, cost), R.style.KbButton_Small) {
                        if (prefs.coins < cost) Toast.makeText(this, R.string.not_enough, Toast.LENGTH_SHORT).show()
                        else { prefs.coins -= cost; prefs.setLevel(k, lvl + 1); rebuild(); refresh() }
                    }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                    if (prefs.freeUpgradeAvailable()) row.addView(kbButton(getString(R.string.upgrade_free), R.style.KbButton_Small) {
                        val shown = Ads.showRewarded(this, onReward = {
                            prefs.freeUpgradeDay = Prefs.todayKey(); prefs.setLevel(k, lvl + 1); rebuild()
                        }, onClosed = {})
                        if (!shown) Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show()
                    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) })
                }
                list.addFull(row, 4)
            }
            val c = prefs.comfort
            list.addFull(label(getString(R.string.comfort) + " · $c/${Prefs.MAX_COMFORT}", 16f, R.color.text), 14)
            if (c < Prefs.MAX_COMFORT) {
                val cost = Prefs.comfortCost(c)
                list.addFull(kbButton(getString(R.string.upgrade_buy, cost), R.style.KbButton_Small) {
                    if (prefs.coins < cost) Toast.makeText(this, R.string.not_enough, Toast.LENGTH_SHORT).show()
                    else { prefs.coins -= cost; prefs.comfort = c + 1; rebuild(); refresh() }
                }, 4)
            }
        }
        rebuild()
        Ads.preload()
        AlertDialog.Builder(this).setTitle(R.string.upgrades).setView(ScrollView(this).apply { addView(list) })
            .setNegativeButton(R.string.close, null).show()
    }
}

/** The home screen picture: the chef next to a big burger. */
private class LogoView(context: Context) : View(context) {
    private var t = 0f
    override fun onDraw(cv: Canvas) {
        val s = minOf(width * 0.42f, height * 0.8f)
        val cx = width / 2f; val cy = height / 2f
        Art.oval(cv, cx, cy, s * 1.05f, s * 0.95f, 0x33FFFFFF)
        Art.item(cv, Item.FRIES, cx - s * 0.62f, cy + s * 0.3f, s * 0.45f)
        Art.item(cv, Item.COLA, cx + s * 0.66f, cy + s * 0.28f, s * 0.45f)
        Art.chef(cv, cx, cy + s * 0.5f, s * 1.2f, false, t)
        Art.item(cv, Item.CHEESEBURGER, cx, cy + s * 0.42f, s * 0.6f)
    }
}
