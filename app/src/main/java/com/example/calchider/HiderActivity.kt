package com.example.calchider

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.*

class HiderActivity : Activity() {
    private val dpm by lazy { getSystemService(DevicePolicyManager::class.java) }
    private val admin by lazy { ComponentName(this, AdminReceiver::class.java) }
    private val prefs by lazy { getSharedPreferences("p", MODE_PRIVATE) }
    private lateinit var list: LinearLayout

    private fun added() = prefs.getStringSet("apps", emptySet())!!.toSet()
    private fun save(s: Set<String>) = prefs.edit().putStringSet("apps", s).apply()
    private fun owner() = dpm.isDeviceOwnerApp(packageName)

    private fun label(pkg: String): String? = try {
        packageManager.getApplicationLabel(
            packageManager.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)).toString()
    } catch (e: PackageManager.NameNotFoundException) { null }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 32) }
        setContentView(ScrollView(this).apply { addView(list) })
        render()
    }

    // app theke ber hole abar lock
    override fun onStop() { super.onStop(); finish() }

    private fun button(title: String, action: () -> Unit) =
        list.addView(Button(this).apply { text = title; setOnClickListener { action() } })

    private fun render() {
        list.removeAllViews()
        if (!owner()) list.addView(TextView(this).apply {
            text = "Setup baki ache. PC theke ei command din:\n\nadb shell dpm set-device-owner $packageName/.AdminReceiver\n"
            setTextIsSelectable(true)
        })
        button("+ App add korun") { pick() }
        added().filter { label(it) != null }.sortedBy { label(it) }.forEach { pkg ->
            val sw = Switch(this).apply {
                text = label(pkg); textSize = 18f; setPadding(0, 32, 0, 32)
                isChecked = owner() && dpm.isApplicationHidden(admin, pkg)
                isEnabled = owner()
                setOnCheckedChangeListener { _, on ->
                    if (!dpm.setApplicationHidden(admin, pkg, on)) {
                        Toast.makeText(context, "Ei app hide/unhide kora gelo na", Toast.LENGTH_SHORT).show()
                        render()
                    }
                }
                setOnLongClickListener { remove(pkg); true }
            }
            list.addView(sw)
        }
        if (owner()) button("Sob unhide kore setup remove") { reset() }
    }

    private fun pick() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName }.distinct()
            .filter { it != packageName && it !in added() }
            .sortedBy { label(it)?.lowercase() }
        val names = apps.map { label(it) ?: it }.toTypedArray()
        val checked = BooleanArray(apps.size)
        AlertDialog.Builder(this).setTitle("App select korun")
            .setMultiChoiceItems(names, checked) { _, i, c -> checked[i] = c }
            .setPositiveButton("Add") { _, _ ->
                save(added() + apps.filterIndexed { i, _ -> checked[i] }); render()
            }.show()
    }

    private fun unhide(pkg: String) {
        if (owner()) dpm.setApplicationHidden(admin, pkg, false)
    }

    private fun remove(pkg: String) {
        AlertDialog.Builder(this).setMessage("List theke remove korben? App ta unhide hobe.")
            .setPositiveButton("Yes") { _, _ -> unhide(pkg); save(added() - pkg); render() }
            .setNegativeButton("No", null).show()
    }

    @Suppress("DEPRECATION")
    private fun reset() {
        AlertDialog.Builder(this).setMessage("Sob app unhide hobe, tarpor uninstall kora jabe.")
            .setPositiveButton("Yes") { _, _ ->
                added().filter { label(it) != null }.forEach { unhide(it) }
                dpm.clearDeviceOwnerApp(packageName); render()
            }.setNegativeButton("No", null).show()
    }
}
