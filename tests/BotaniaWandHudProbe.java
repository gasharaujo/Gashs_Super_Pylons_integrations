import com.sun.jdi.BooleanValue;
import com.sun.jdi.ClassType;
import com.sun.jdi.InvocationException;
import com.sun.jdi.ObjectReference;
import com.sun.jdi.StringReference;
import com.sun.jdi.ThreadReference;
import com.sun.jdi.Value;
import com.sun.jdi.event.BreakpointEvent;
import com.sun.jdi.request.EventRequest;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;

/** Runs Botania's wand HUD icon code against real block entities without opening a game window. */
public final class BotaniaWandHudProbe {
    public static void main(String[] args) throws Exception {
        var connector = com.sun.jdi.Bootstrap.virtualMachineManager().attachingConnectors().stream()
            .filter(candidate -> candidate.name().equals("com.sun.jdi.SocketAttach")).findFirst().orElseThrow();
        var settings = connector.defaultArguments();
        settings.get("hostname").setValue("127.0.0.1");
        settings.get("port").setValue(args[0]);
        settings.get("timeout").setValue("10000");
        var vm = connector.attach(settings);
        try {
            var owner = (ClassType) vm.classesByName(args[1] + ".botania.api.block_entity.BindableSpecialFlowerBlockEntity")
                .getFirst();
            var entry = vm.eventRequestManager().createBreakpointRequest(owner.methodsByName("tickFlower").getFirst().location());
            entry.setSuspendPolicy(EventRequest.SUSPEND_EVENT_THREAD);
            entry.addCountFilter(1);
            entry.enable();
            var events = vm.eventQueue().remove(Duration.ofSeconds(15).toMillis());
            require(events != null, "Flower did not tick. Verify the fixture chunk is force-loaded.");
            for (var event : events) {
                if (event instanceof BreakpointEvent breakpoint && breakpoint.request() == entry) {
                    var thread = breakpoint.thread();
                    var flower = thread.frame(0).thisObject();
                    checkIcons(thread, flower, owner);
                    System.out.println("PASS: saved pylon, newly bound pylon, unbound flower and native spreader HUD icons");
                    return;
                }
            }
            throw new AssertionError("No flower breakpoint hit");
        } finally {
            vm.dispose();
        }
    }

    private static void checkIcons(ThreadReference thread, ObjectReference flower, ClassType owner) throws Exception {
        var pylonPos = (ObjectReference) invoke(thread, flower, owner, "getBindingPos");
        require(pylonPos != null, "Fixture flower has no saved pylon binding");
        var receiver = (ObjectReference) invoke(thread, flower, owner, "findBoundTile");
        require(receiver != null && receiver.referenceType().name().startsWith("jdk.proxy"), "Expected a proxied pylon mana receiver");
        checkIcon(thread, flower, owner, "gash_super_pylons:super_pylon");

        invoke(thread, flower, owner, "setBindingPos", (Value) null);
        var unbound = describe(thread, (ObjectReference) invoke(thread, flower, owner, "getHudIcon"));
        var fallback = describe(thread, (ObjectReference) invoke(thread, flower, owner, "getDefaultHudIcon"));
        require(unbound.equals(fallback), "Unbound flower returned " + unbound + " instead of " + fallback);

        bind(thread, flower, owner, pylonPos);
        checkIcon(thread, flower, owner, "gash_super_pylons:super_pylon");

        var posType = (ClassType) pylonPos.referenceType();
        var vm = thread.virtualMachine();
        var spreaderPos = posType.newInstance(thread, posType.methodsByName("<init>", "(III)V").getFirst(),
            List.of(vm.mirrorOf(4), vm.mirrorOf(80), vm.mirrorOf(5)), ObjectReference.INVOKE_SINGLE_THREADED);
        bind(thread, flower, owner, spreaderPos);
        checkIcon(thread, flower, owner, "botania:mana_spreader");
    }

    private static void bind(ThreadReference thread, ObjectReference flower, ClassType owner, ObjectReference pos) throws Exception {
        var bound = (BooleanValue) invoke(thread, flower, owner, "bindTo", null, null, pos, null);
        require(bound.value(), "Wand binding failed at " + describe(thread, pos));
    }

    private static void checkIcon(ThreadReference thread, ObjectReference flower, ClassType owner, String expected) throws Exception {
        var icon = (ObjectReference) invoke(thread, flower, owner, "getHudIcon");
        var result = describe(thread, icon);
        // Minecraft 1.20.1 prints only the item path for these stacks.
        var legacy = "1 " + expected.substring(expected.indexOf(':') + 1);
        require(result.contains(expected.replace(':', '.')) || result.contains(expected) || result.equals(legacy),
            "Expected " + expected + " HUD icon, got " + result);
    }

    private static String describe(ThreadReference thread, ObjectReference object) throws Exception {
        var toString = ((ClassType) object.referenceType()).concreteMethodByName("toString", "()Ljava/lang/String;");
        return ((StringReference) object.invokeMethod(thread, toString, List.of(), ObjectReference.INVOKE_SINGLE_THREADED)).value();
    }

    private static Value invoke(ThreadReference thread, ObjectReference object, ClassType owner, String name, Value... args) throws Exception {
        try {
            return object.invokeMethod(thread, owner.methodsByName(name).getFirst(), Arrays.asList(args), ObjectReference.INVOKE_SINGLE_THREADED);
        } catch (InvocationException failure) {
            throw new AssertionError(name + " threw " + failure.exception().referenceType().name(), failure);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
