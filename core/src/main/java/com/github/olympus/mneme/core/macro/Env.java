package com.github.olympus.mneme.core.macro;

import java.util.List;

public interface Env {
    Object lookup(String name);

    default Object call(String name, List<Object> args) {
        return null;
    }
}
