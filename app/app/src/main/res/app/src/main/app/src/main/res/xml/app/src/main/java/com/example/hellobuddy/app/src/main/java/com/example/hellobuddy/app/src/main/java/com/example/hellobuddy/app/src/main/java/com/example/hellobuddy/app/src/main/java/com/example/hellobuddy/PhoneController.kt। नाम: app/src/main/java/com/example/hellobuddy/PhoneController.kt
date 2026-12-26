package com.example.hellobuddy

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.SmsManager

object PhoneController {

    fun step(ctx: Context, r: BuddyReply): String {
        val svc = BuddyAccessibilityService.instance
        return when (r.action) {
            "open_app" -> { openApp(ctx, r.target); "opened app ${r.target}" }
            "click" -> { val ok = svc?.clickItem(r.index) ?: false; "clicked item ${r.index} ok=$ok" }
            "long_click" -> { svc?.longClickItem(r.index); "long pressed item ${r.index}" }
            "type" -> { svc?.typeIntoItem(r.index, r.text); "typed '${r.text}'" }
            "scroll_down" -> { svc?.swipe(true); "scrolled down" }
            "scroll_up" -> { svc?.swipe(false); "scrolled up" }
            "back" -> { svc?.goBack(); "went back" }
            "home" -> { svc?.goHome(); "went home" }
            "call" -> {
                val i = Intent(Intent.ACTION_CALL, Uri.parse("tel:" + r.target))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i); "called ${r.target}"
            }
            "send_sms" -> {
                SmsManager.getDefault().sendTextMessage(r.target, null, r.text, null, null)
                "sent sms to ${r.target}"
            }
            else -> "waited"
        }
    }

    private fun openApp(ctx: Context, name: String) {
        val pm = ctx.packageManager
        val match = pm.getInstalledApplications(0).firstOrNull {
            pm.getApplicationLabel(it).toString().equals(name, ignoreCase = true)
        } ?: return
        val launch = pm.getLaunchIntentForPackage(match.packageName) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(launch)
    }
}
