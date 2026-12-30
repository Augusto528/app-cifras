package com.augusto.cifras.data.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.augusto.cifras.MainActivity
import com.augusto.cifras.R
import com.augusto.cifras.appContainer
import com.augusto.cifras.settings.ReminderTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Lembretes de tocadas e ensaios. Há um alarme só, para o próximo horário de aviso; quando ele
 * toca, o app olha o que está marcado e agenda o seguinte. Assim nada precisa ser refeito quando
 * uma data muda no calendário.
 */
object Reminders {
    private const val CHANNEL = "eventos"
    private const val EXTRA_DAY = "dia"

    /** Próximo aviso depois de [now]: a hora dele e o dia dos eventos de que ele fala. */
    fun next(now: LocalDateTime, time: ReminderTime): Pair<LocalDateTime, LocalDate>? =
        (0L..1L).flatMap { ahead ->
            val day = now.toLocalDate().plusDays(ahead)
            listOfNotNull(
                (day.atTime(DAY_HOUR, 0) to day).takeIf { time.onDay },
                (day.atTime(EVE_HOUR, 0) to day.plusDays(1)).takeIf { time.onEve },
            )
        }.filter { it.first > now }.minByOrNull { it.first }

    fun schedule(context: Context, time: ReminderTime) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val next = next(LocalDateTime.now(), time)
        val intent = Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_DAY, next?.second?.toEpochDay() ?: 0L)
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (next == null) alarms.cancel(pending)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.first.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), pending)
    }

    /** Mostra os avisos do dia que o alarme trouxe (nenhum, quando o aparelho só foi ligado) e agenda o próximo. */
    suspend fun onAlarm(context: Context, intent: Intent) {
        val container = context.appContainer
        val time = container.settingsRepository.settings.first().reminder
        val day = intent.getLongExtra(EXTRA_DAY, 0L)
        val today = LocalDate.now().toEpochDay()
        if (time != ReminderTime.OFF && day >= today) {
            val shows = container.setlistRepository.observeSetlists().first().filter { it.eventDate == day }
                .map { it.id to ("Tocada: ${it.name}" to "${it.songCount} ${if (it.songCount == 1) "item" else "itens"} no repertório") }
            val rehearsals = container.rehearsals.observeAll().first().filter { it.day == day }.map { r ->
                val name = r.setlistName ?: r.title.ifBlank { null }
                r.id to ((if (name == null) "Ensaio" else if (name.startsWith("ensaio", ignoreCase = true)) name else "Ensaio: $name") to if (r.setlistName != null) r.title else "")
            }
            val prefix = if (day == today) "Hoje" else "Amanhã"
            (shows + rehearsals).forEach { (id, text) -> show(context, id, "$prefix · ${text.first}", text.second) }
        }
        schedule(context, time)
    }

    private fun show(context: Context, id: String, title: String, text: String) {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Tocadas e ensaios", NotificationManager.IMPORTANCE_DEFAULT))
        if (!manager.areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // A permissão pode ser tirada entre a pergunta e o aviso.
        runCatching { manager.notify(id.hashCode(), notification) }
    }

    private const val DAY_HOUR = 8
    private const val EVE_HOUR = 19
}

/** Recebe o alarme do lembrete e, quando o aparelho liga, agenda de novo (o Android esquece os alarmes). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        context.appContainer.applicationScope.launch {
            try {
                runCatching { Reminders.onAlarm(context.applicationContext, intent) }
            } finally {
                pending.finish()
            }
        }
    }
}
