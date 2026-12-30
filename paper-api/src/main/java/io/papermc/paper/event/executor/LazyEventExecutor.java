package io.papermc.paper.event.executor;

import java.lang.reflect.Method;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;

/**
 * Defines the class that calls an event handler when its first event comes. Most handlers of a server get none while it starts.
 */
final class LazyEventExecutor implements EventExecutor {

    private final Method method;
    private final Class<? extends Event> eventClass;
    private volatile EventExecutor executor;

    LazyEventExecutor(final Method method, final Class<? extends Event> eventClass) {
        this.method = method;
        this.eventClass = eventClass;
    }

    @Override
    public void execute(final Listener listener, final Event event) throws EventException {
        if (!this.eventClass.isInstance(event)) {
            return;
        }
        EventExecutor executor = this.executor;
        if (executor == null) {
            executor = this.define();
        }
        executor.execute(listener, event);
    }

    private synchronized EventExecutor define() {
        if (this.executor == null) {
            this.executor = EventExecutorFactory.define(this.method, this.eventClass);
        }
        return this.executor;
    }

    @Override
    public String toString() {
        return "LazyEventExecutor['" + this.method + "']";
    }
}
