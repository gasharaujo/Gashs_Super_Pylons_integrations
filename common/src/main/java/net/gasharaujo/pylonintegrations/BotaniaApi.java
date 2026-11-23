package net.gasharaujo.pylonintegrations;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

final class BotaniaApi {
    private static final ClassValue<Method[]> METHODS = new ClassValue<>() {
        @Override protected Method[] computeValue(Class<?> type) { return type.getMethods(); }
    };

    private BotaniaApi() {}

    static boolean enabled() { return Platform.loaded("botania") && IntegrationConfig.enabled("botania"); }

    private static class Namespace {
        private static final String VALUE = root();
        private static String root() {
            for (String prefix : new String[] {"vazkii.botania.", "velrondevs.botania."}) {
                try {
                    Class.forName(prefix + "api.BotaniaAPI", false, BotaniaApi.class.getClassLoader());
                    return prefix;
                } catch (ClassNotFoundException ignored) { }
            }
            throw new IllegalStateException("Botania mana API is unavailable");
        }
    }

    static Class<?> type(String path) {
        try {
            return Class.forName(Namespace.VALUE + path);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("Missing Botania API class " + path, exception);
        }
    }

    static Object field(String path, String name) {
        try {
            return type(path).getField(name).get(null);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Missing Botania API field " + path + "." + name, exception);
        }
    }

    static Object call(Object receiver, String name, Object... arguments) {
        Class<?> type = receiver instanceof Class<?> clazz ? clazz : receiver.getClass();
        for (Method method : METHODS.get(type)) {
            if (method.isBridge() || !method.getName().equals(name) ||
                !parametersMatch(method.getParameterTypes(), arguments)) continue;
            Object target = receiver instanceof Class<?> ? null : receiver;
            try {
                return method.invoke(target, arguments);
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException("Inaccessible Botania API " + method, exception);
            } catch (InvocationTargetException exception) {
                throw new IllegalStateException("Botania API call failed " + method, exception.getCause());
            }
        }
        return null;
    }

    private static boolean parametersMatch(Class<?>[] types, Object[] values) {
        if (types.length != values.length) return false;
        for (int index = 0; index < types.length; index++) {
            Object value = values[index];
            Class<?> type = types[index];
            if (type == int.class) type = Integer.class;
            if (value == null ? type.isPrimitive() : !type.isInstance(value)) return false;
        }
        return true;
    }

    static int number(Object value, int fallback) {
        return value instanceof Number number ? number.intValue() : fallback;
    }

    static void network(Object receiver, boolean join) {
        var api = call(type("api.BotaniaAPI"), "instance");
        var network = call(api, "getManaNetworkInstance");
        var action = field("api.mana.ManaNetworkAction", join ? "ADD" : "REMOVE");
        call(network, "fireManaNetworkEvent", receiver, field("api.mana.ManaBlockType", "COLLECTOR"), action);
        call(network, "fireManaNetworkEvent", receiver, field("api.mana.ManaBlockType", "POOL"), action);
    }
}
