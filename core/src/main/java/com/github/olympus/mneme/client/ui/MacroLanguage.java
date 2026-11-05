package com.github.olympus.mneme.client.ui;

import com.github.olympus.mneme.client.SoundNames;
import com.github.olympus.mneme.core.macro.Keyword;
import com.github.olympus.mneme.core.macro.Script;
import com.github.olympus.mneme.core.macro.ScriptProblem;
import com.github.olympus.mneme.core.macro.Variables;
import com.github.olympus.proteus.client.ui.code.Kind;
import com.github.olympus.proteus.client.ui.code.Language;
import com.github.olympus.proteus.client.ui.code.Problem;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;

public final class MacroLanguage {
    private MacroLanguage() {
    }

    public static Language create() {
        Language.Builder builder = Language.builder(text("mneme.macros.help.title"))
                .comment("#")
                .block(Keyword.END.word(), Keyword.REPEAT.word(), Keyword.FOR.word(), Keyword.WHILE.word(),
                        Keyword.IF.word())
                .middle(Keyword.ELSE.word())
                .word("from", "to", "step", "until", "for", "and", "or", "not", "contains")
                .mark(Pattern.compile("\\{[^{}]*}"), Kind.VARIABLE)
                .validator(source -> Script.parse(source).problems().stream().map(MacroLanguage::problem).toList());
        for (Keyword keyword : Keyword.values()) {
            Language.Entry entry = Language.Entry.of(keyword.word(), keyword.usage(),
                    text("mneme.macros.help." + keyword.id()))
                    .detail(text("mneme.macros.help." + keyword.id() + ".detail"))
                    .examples(keyword.examples().toArray(String[]::new))
                    .aliases(keyword.aliases().toArray(String[]::new));
            switch (keyword) {
                case SOUND -> entry = entry.values(SoundNames.names().toArray(String[]::new));
                case IF, WHILE -> entry = entry.values(Variables.GAME.toArray(String[]::new));
                case WAIT -> entry = entry.values("until");
                default -> {
                }
            }
            builder.entry(entry);
        }
        builder.reference(reference("variables", String.join(", ", Variables.GAME)));
        builder.reference(reference("mine", ""));
        builder.reference(reference("tests", ""));
        builder.reference(reference("functions", String.join(", ", Variables.FUNCTIONS)));
        return builder.build();
    }

    private static Language.Entry reference(String id, String list) {
        return Language.Entry.of(id, text("mneme.macros.ref." + id), text("mneme.macros.ref." + id + ".summary"))
                .detail(text("mneme.macros.ref." + id + ".detail", list));
    }

    private static Problem problem(ScriptProblem problem) {
        return new Problem(problem.line(), problem.message());
    }

    private static String text(String key, Object... arguments) {
        return Component.translatable(key, arguments).getString();
    }
}
