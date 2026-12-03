package com.example.data

import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppsScriptSyncClient {
  private const val PREFS_NAME = "kas_blok_d1_migration_prefs"
  private const val KEY_LAST_URL = "last_apps_script_url"
  private const val BUNDLED_ASSET_NAME = "migration_bundle.json"

  const val DEFAULT_APPS_SCRIPT_URL =
    "https://script.google.com/macros/s/AKfycbx6om_wZ3WpM-fb8oqUNHWvbV5NxpG01Hi8fQMxGyUnf9aL3b1rdd0a7U_lnqTF4-tGvw/exec"

  val APPS_SCRIPT_DOGET_SNIPPET =
    """
    // Tempelkan 3 baris ini di PALING ATAS fungsi doGet(e) Anda (aman, tidak mengubah HTML):
    if (e && e.parameter && e.parameter.kasblokd1 === '1') {
      return eksporKasBlokD1_();
    }

    // Lalu tambahkan fungsi ini di bagian bawah Code.gs (otomatis membaca tab houses, house_contacts, payments, expenses, fee_settings):
    function eksporKasBlokD1_() {
      var ss = SpreadsheetApp.getActiveSpreadsheet();
      var toRows = function(name) {
        var sh = ss.getSheetByName(name);
        if (!sh) return [];
        var vals = sh.getDataRange().getValues();
        if (vals.length < 2) return [];
        var hdr = vals[0].map(function(h) { return String(h).trim(); });
        return vals.slice(1).map(function(r) {
          var o = {};
          hdr.forEach(function(k, i) { o[k] = r[i]; });
          return o;
        });
      };
      var fmtDate = function(v) {
        if (!v) return "";
        if (Object.prototype.toString.call(v) === "[object Date]") {
          return Utilities.formatDate(v, Session.getScriptTimeZone(), "yyyy-MM-dd");
        }
        return String(v).trim();
      };

      var houses = toRows("houses");
      var contacts = toRows("house_contacts");
      var payments = toRows("payments");
      var expenses = toRows("expenses");
      var fees = toRows("fee_settings");

      var monthlyFee = 10000;
      if (fees.length > 0 && Number(fees[fees.length - 1].monthly_fee) > 0) {
        monthlyFee = Number(fees[fees.length - 1].monthly_fee);
      }

      var uuidToHouse = {};
      var phoneByUuid = {};
      contacts.forEach(function(c) {
        if (c.house_id && c.phone) phoneByUuid[String(c.house_id).trim()] = String(c.phone).trim();
      });
      var residents = [];
      houses.forEach(function(h) {
        var id = String(h.id || "").trim();
        var block = String(h.block_name || h.house_number || "").trim();
        if (id && block) {
          uuidToHouse[id] = block;
          residents.push({
            houseId: block,
            name: String(h.resident_name || "").trim(),
            phone: phoneByUuid[id] || ""
          });
        }
      });

      var yearMap = {};
      var ensureYear = function(y) {
        if (!yearMap[y]) {
          yearMap[y] = { year: Number(y), openingBalance: 0, duesMonths: {}, duesPaidDates: {}, transactions: [] };
        }
        return yearMap[y];
      };

      payments.forEach(function(p) {
        var st = String(p.status || "").trim().toLowerCase();
        if (st !== "lunas" && st !== "paid") return;
        var hId = uuidToHouse[String(p.house_id || "").trim()];
        var y = Number(p.payment_year);
        var m = Number(p.payment_month);
        if (!hId || !y || m < 1 || m > 12) return;
        var yr = ensureYear(y);
        if (!yr.duesMonths[hId]) yr.duesMonths[hId] = [];
        if (yr.duesMonths[hId].indexOf(m) === -1) yr.duesMonths[hId].push(m);
        var pd = fmtDate(p.paid_at);
        if (pd) yr.duesPaidDates[hId + "_" + m] = pd;
      });

      expenses.forEach(function(ex) {
        var amt = Number(ex.amount) || 0;
        var d = fmtDate(ex.expense_date);
        if (amt <= 0 || !d) return;
        var y = Number(d.slice(0, 4)) || new Date().getFullYear();
        ensureYear(y).transactions.push({
          date: d,
          type: "EXPENSE",
          category: String(ex.category || "Operasional"),
          amount: amt,
          note: String(ex.description || ex.category || "")
        });
      });

      var years = Object.keys(yearMap).sort().map(function(k) { return yearMap[k]; });
      if (years.length === 0) ensureYear(new Date().getFullYear());
      var out = {
        monthlyFee: monthlyFee,
        residents: residents,
        years: years.length ? years : [yearMap[new Date().getFullYear()]]
      };
      return ContentService.createTextOutput(JSON.stringify(out))
        .setMimeType(ContentService.MimeType.JSON);
    }
    """.trimIndent()

  fun loadSavedUrl(context: Context): String {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    return prefs.getString(KEY_LAST_URL, null)?.takeIf { it.isNotBlank() }
      ?: DEFAULT_APPS_SCRIPT_URL
  }

  fun saveUrl(context: Context, url: String) {
    val clean = url.trim()
    if (clean.startsWith("https://")) {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_LAST_URL, clean)
        .apply()
    }
  }

  fun loadBundledMigrationAssetIfPresent(context: Context): String? =
    try {
      context.assets.open(BUNDLED_ASSET_NAME).bufferedReader(Charsets.UTF_8).use { reader ->
        reader.readText().takeIf { it.isNotBlank() }
      }
    } catch (_: IOException) {
      null
    }

  suspend fun fetchFromAppsScript(rawUrl: String): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val cleanUrl = rawUrl.trim()
        require(cleanUrl.startsWith("https://")) {
          "Link Web App wajib diawali https://."
        }
        val targetUrl =
          if ("kasblokd1=" in cleanUrl || "format=" in cleanUrl) cleanUrl
          else if ('?' in cleanUrl) "$cleanUrl&kasblokd1=1"
          else "$cleanUrl?kasblokd1=1"

        val body = executeHttpsGetFollowingRedirects(targetUrl, maxRedirects = 6)
        Result.success(body)
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private fun executeHttpsGetFollowingRedirects(initialUrl: String, maxRedirects: Int): String {
    var currentUrl = initialUrl
    repeat(maxRedirects + 1) {
      require(currentUrl.startsWith("https://")) {
        "Pengalihan URL harus tetap menggunakan HTTPS."
      }
      val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        instanceFollowRedirects = false
        connectTimeout = 15_000
        readTimeout = 20_000
        setRequestProperty("Accept", "application/json, text/plain, */*")
      }
      try {
        val code = conn.responseCode
        if (code in 300..399) {
          val location =
            conn.getHeaderField("Location")
              ?: throw IOException("Server mengalihkan tanpa alamat tujuan (HTTP $code).")
          currentUrl = URL(URL(currentUrl), location).toString()
        } else if (code in 200..299) {
          val stream = conn.inputStream
          return stream.bufferedReader(Charsets.UTF_8).use { reader ->
            val text = reader.readText()
            if (text.length > 4_000_000) {
              throw IOException("Ukuran data respons terlalu besar (>4 MB).")
            }
            text
          }
        } else {
          val errText = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
          throw IOException("Gagal menghubungi Apps Script (HTTP $code). ${errText.take(120)}".trim())
        }
      } finally {
        conn.disconnect()
      }
    }
    throw IOException("Terlalu banyak pengalihan (redirect) dari link Apps Script.")
  }
}
