package com.github.olympus.mneme.core.macro;

import java.util.List;

public sealed interface Step {
    record Say(String text) implements Step {
    }

    record Command(String text) implements Step {
    }

    record Echo(String text) implements Step {
    }

    record Toast(String text) implements Step {
    }

    record Sound(String name, float volume, float pitch) implements Step {
    }

    record Copy(String text) implements Step {
    }

    record Run(String name) implements Step {
    }

    record Wait(int ticks) implements Step {
    }

    record WaitText(String text) implements Step {
    }

    record WaitUntil(Expr test, int timeout) implements Step {
    }

    record Set(String name, Expr value) implements Step {
    }

    record If(Expr test, List<Step> then, List<Step> otherwise) implements Step {
    }

    record Repeat(int times, List<Step> body) implements Step {
    }

    record For(String name, Expr from, Expr to, Expr step, List<Step> body) implements Step {
    }

    record While(Expr test, List<Step> body) implements Step {
    }

    record Break() implements Step {
    }

    record Continue() implements Step {
    }

    record Stop() implements Step {
    }
}
