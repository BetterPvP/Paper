package io.papermc.paper.event.executor;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LazyEventExecutorTest {

    private static final List<String> CALLS = new ArrayList<>();

    @BeforeEach
    void clear() {
        CALLS.clear();
    }

    @Test
    void callsEveryKindOfHandlerForEachEvent() throws Exception {
        for (final String handler : List.of("open", "hidden", "shared", "inherited")) {
            final EventExecutor executor = executor(handler);
            executor.execute(new Handlers(), new TestEvent());
            executor.execute(new Handlers(), new ChildEvent());
        }
        assertEquals(List.of("open", "open", "hidden", "hidden", "shared", "shared", "inherited", "inherited"), CALLS);
    }

    @Test
    void ignoresOtherEvents() throws Exception {
        final EventExecutor executor = executor("open");
        executor.execute(new Handlers(), new OtherEvent());
        executor.execute(new Handlers(), new TestEvent());
        executor.execute(new Handlers(), new OtherEvent());
        assertEquals(List.of("open"), CALLS);
    }

    @Test
    void throwsWhatTheHandlerThrows() throws Exception {
        final EventExecutor executor = executor("failing");
        for (int i = 0; i < 2; i++) {
            assertSame(Handlers.FAILURE, assertThrows(IllegalStateException.class, () -> executor.execute(new Handlers(), new TestEvent())));
        }
    }

    @Test
    void namesItsHandler() throws Exception {
        assertTrue(executor("open").toString().contains("Handlers.open("));
    }

    private static EventExecutor executor(final String name) throws NoSuchMethodException {
        final Class<?> owner = name.equals("inherited") ? BaseHandlers.class : Handlers.class;
        final Method method = owner.getDeclaredMethod(name, TestEvent.class);
        return EventExecutor.create(method, TestEvent.class);
    }

    private static class BaseHandlers implements Listener {
        public void inherited(final TestEvent event) {
            CALLS.add("inherited");
        }
    }

    private static final class Handlers extends BaseHandlers {
        private static final IllegalStateException FAILURE = new IllegalStateException();

        public void open(final TestEvent event) {
            CALLS.add("open");
        }

        private void hidden(final TestEvent event) {
            CALLS.add("hidden");
        }

        private static void shared(final TestEvent event) {
            CALLS.add("shared");
        }

        private void failing(final TestEvent event) {
            throw FAILURE;
        }
    }

    private static class TestEvent extends Event {
        private static final HandlerList HANDLERS = new HandlerList();

        @Override
        public HandlerList getHandlers() {
            return HANDLERS;
        }
    }

    private static final class ChildEvent extends TestEvent {
    }

    private static final class OtherEvent extends Event {
        private static final HandlerList HANDLERS = new HandlerList();

        @Override
        public HandlerList getHandlers() {
            return HANDLERS;
        }
    }
}
