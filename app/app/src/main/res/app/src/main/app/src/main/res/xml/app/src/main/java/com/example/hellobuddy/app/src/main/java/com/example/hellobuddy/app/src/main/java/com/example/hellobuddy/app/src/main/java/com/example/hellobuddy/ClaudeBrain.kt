package com.example.hellobuddy

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class BuddyReply(
    val action: String,
    val index: Int,
    val target: String,
    val text: String,
    val say: String
)

object ClaudeBrain {
    private val client = OkHttpClient.Builder()
        .readTimeout(60, TimeUnit.SECONDS).build()

    private const val SYSTEM = """
You are the brain of a voice assistant that controls the user's Android phone, step by step.
Each turn you get the user's task, the steps done so far, and the current screen as a numbered list.
Reply with ONLY one JSON object and nothing else:
{"action":"open_app|click|long_click|type|scroll_down|scroll_up|back|home|call|send_sms|wait|done",
 "index":0,
 "target":"app name or phone number",
 "text":"text to type or message body",
 "say":"very short sentence to speak, in the user's language"}
Rules:
- Do ONE step per turn, then you will see the new screen.
- Use click with the index of the item on screen. To search a contact, click the search box, type the name, then click the result.
- To call from an app (Instagram, Messenger, WhatsApp, Phone), open the chat or contact, then click the call button.
- When the whole task is finished, reply action done.
- If the task is impossible or the screen is unclear after several tries, reply done and say why.
- Never enter passwords or payment details. Never send money.
"""

    suspend fun nextStep(task: String, history: List<String>, screen: String): BuddyReply =
        withContext(Dispatchers.IO) {
            val userMsg = "TASK: $task\n\nSTEPS SO FAR:\n" +
                (if (history.isEmpty()) "(none)" else history.joinToString("\n")) +
                "\n\nCURRENT SCREEN:\n$screen"
            val body = JSONObject()
                .put("model", Constants.CLAUDE_MODEL)
                .put("max_tokens", 300)
                .put("system", SYSTEM)
                .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", userMsg)))
            val req = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .addHeader("x-api-key", Constants.CLAUDE_API_KEY)
                .addHeader("anthropic-version", "2023-06-01")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()
            try {
                client.newCall(req).execute().use { r ->
                    val raw = JSONObject(r.body!!.string())
                    val txt = raw.getJSONArray("content").getJSONObject(0).getString("text")
                    val j = JSONObject(txt.substring(txt.indexOf('{'), txt.lastIndexOf('}') + 1))
                    BuddyReply(
                        j.optString("action", "done"),
                        j.optInt("index", -1),
                        j.optString("target"),
                        j.optString("text"),
                        j.optString("say", "")
                    )
                }
            } catch (e: Exception) {
                BuddyReply("done", -1, "", "", "Sorry, something went wrong")
            }
        }
}
