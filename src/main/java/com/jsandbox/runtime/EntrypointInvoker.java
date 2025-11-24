package com.jsandbox.runtime;

import com.jsandbox.model.EntryType;
import com.jsandbox.model.TaskRequest;

import java.lang.reflect.Method;

/**
 * Handles different entry strategies for executing compiled classes.
 */
final class EntrypointInvoker {
    private EntrypointInvoker() {
    }

    static Object invoke(Class<?> targetClass, TaskRequest request) throws Exception {
        EntryType entryType = request.getEntryType();
        String entryMethod = request.getEntryMethod();
        switch (entryType) {
            case MAIN_METHOD:
                Method main = targetClass.getMethod(entryMethod, String[].class);
                String[] args = request.getEntryArgs().toArray(new String[0]);
                return main.invoke(null, (Object) args);
            case STATIC_METHOD:
                Method staticMethod = targetClass.getMethod(entryMethod);
                return staticMethod.invoke(null);
            case INSTANCE_METHOD:
                Object instance = targetClass.getDeclaredConstructor().newInstance();
                Method method = targetClass.getMethod(entryMethod);
                return method.invoke(instance);
            default:
                throw new IllegalArgumentException("Unsupported entry type: " + entryType);
        }
    }
}
