package com.ritesh.jobtracker;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.List;

import org.junit.jupiter.api.Test;

class ControllerTemplateClasspathTest {
    private static final List<String> CONTROLLER_VIEWS = List.of(
            "account",
            "dashboard",
            "error",
            "login",
            "not-allowed",
            "privacy");

    @Test
    void everyControllerViewHasAClasspathTemplate() {
        ClassLoader classLoader = getClass().getClassLoader();

        for (String view : CONTROLLER_VIEWS) {
            assertNotNull(classLoader.getResource("templates/" + view + ".html"),
                    () -> "Missing classpath template for controller view: " + view);
        }
    }
}
