package com.minitask.testing;

import com.minitask.notifications.AlarmScheduler;

import java.util.EnumMap;
import java.util.Map;

/** Records the single pending alarm per kind, as AlarmManager would. */
public class FakeAlarmScheduler implements AlarmScheduler {
    public static final class Alarm {
        public final long at;
        public final String reminderDate;
        Alarm(long at, String reminderDate) { this.at = at; this.reminderDate = reminderDate; }
    }

    public final Map<Kind, Alarm> pending = new EnumMap<>(Kind.class);

    @Override public void schedule(Kind kind, long at, String reminderDate) { pending.put(kind, new Alarm(at, reminderDate)); }
    @Override public void cancel(Kind kind) { pending.remove(kind); }

    public Alarm get(Kind kind) { return pending.get(kind); }
}
