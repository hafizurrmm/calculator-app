package com.example.calchider

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import java.math.BigDecimal
import java.math.MathContext
import java.security.MessageDigest

class MainActivity : Activity() {
    private var expr = ""
    private lateinit var display: TextView
    private val prefs by lazy { getSharedPreferences("p", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16, 16, 16, 16) }
        display = TextView(this).apply { textSize = 40f; gravity = Gravity.END or Gravity.BOTTOM; text = "0" }
        root.addView(display, LinearLayout.LayoutParams(-1, 0, 2f))
        listOf("C ⌫ % ÷", "7 8 9 ×", "4 5 6 -", "1 2 3 +", "00 0 . =").forEach { line ->
            val row = LinearLayout(this)
            line.split(" ").forEach { key ->
                val b = Button(this).apply { text = key; textSize = 24f; setOnClickListener { press(key) } }
                row.addView(b, LinearLayout.LayoutParams(0, -1, 1f))
            }
            root.addView(row, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(root)
        if (!prefs.contains("pin"))
            Toast.makeText(this, "4+ digit passcode likhe = chapun", Toast.LENGTH_LONG).show()
    }

    private fun press(key: String) {
        when (key) {
            "C" -> expr = ""
            "⌫" -> expr = expr.dropLast(1)
            "=" -> { equalsPressed(); return }
            else -> expr += key
        }
        show()
    }

    private fun show() { display.text = expr.ifEmpty { "0" } }

    private fun hash(s: String) = MessageDigest.getInstance("SHA-256")
        .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun equalsPressed() {
        val saved = prefs.getString("pin", null)
        val isPin = expr.length >= 4 && expr.all { it.isDigit() }
        if (saved == null && isPin) {
            val pin = expr
            AlertDialog.Builder(this).setMessage("$pin ke passcode set korben?")
                .setPositiveButton("Yes") { _, _ ->
                    prefs.edit().putString("pin", hash(pin)).apply(); expr = ""; show()
                }.setNegativeButton("No", null).show()
        } else if (isPin && hash(expr) == saved) {
            expr = ""; show()
            startActivity(Intent(this, HiderActivity::class.java))
        } else if (expr.isNotEmpty()) {
            val result = calculate(expr)
            display.text = result ?: "Error"
            expr = result ?: ""
        }
    }

    // × ÷ % age, tarpor + -
    private fun calculate(s: String): String? = try {
        val t = Regex("\\d*\\.?\\d+|\\d+\\.|[-+×÷%]").findAll(s).map { it.value }.toList()
        var i = 0
        fun number(): BigDecimal {
            var sign = BigDecimal.ONE
            if (t[i] == "-") { sign = sign.negate(); i++ }
            var n = BigDecimal(t[i++]).multiply(sign)
            while (i < t.size && t[i] == "%") { n = n.divide(BigDecimal(100)); i++ }
            return n
        }
        fun term(): BigDecimal {
            var v = number()
            while (i < t.size && (t[i] == "×" || t[i] == "÷")) {
                val op = t[i++]
                v = if (op == "×") v.multiply(number()) else v.divide(number(), MathContext.DECIMAL64)
            }
            return v
        }
        var v = term()
        while (i < t.size) {
            val op = t[i++]
            require(op == "+" || op == "-")
            v = if (op == "+") v.add(term()) else v.subtract(term())
        }
        v.stripTrailingZeros().toPlainString()
    } catch (e: Exception) { null }
}
