package com.github.olympus.mneme.client.ui;

import com.github.olympus.mneme.client.SoundNames;
import com.github.olympus.mneme.core.macro.Keyword;
import com.github.olympus.mneme.core.macro.Script;
import com.github.olympus.mneme.core.macro.ScriptProblem;
import com.github.olympus.proteus.client.ui.code.Language;
import com.github.olympus.proteus.client.ui.code.Problem;
import net.minecraft.network.chat.Component;

public final class MacroLanguage {
    private MacroLanguage() {
    }

    public static Language create() {
        Language.Builder builder = Language.builder(text("mneme.macros.help.title"))
                .comment("#")
                .block(Keyword.REPEAT.word(), Keyword.END.word())
                .validator(source -> Script.parse(source).problems().stream().map(MacroLanguage::problem).toList());
        for (Keyword keyword : Keyword.values()) {
            Language.Entry entry = Language.Entry.of(keyword.word(), keyword.usage(),
                    text("mneme.macros.help." + keyword.id()))
                    .detail(text("mneme.macros.help." + keyword.id() + ".detail"))
                    .examples(keyword.examples().toArray(String[]::new))
                    .aliases(keyword.aliases().toArray(String[]::new));
            if (keyword == Keyword.SOUND) {
                entry = entry.values(SoundNames.names().toArray(String[]::new));
            }
            builder.entry(entry);
        }
        return builder.build();
    }

    private static Problem problem(ScriptProblem problem) {
        return new Problem(problem.line(), problem.message());
    }

    private static String text(String key) {
        return Component.translatable(key).getString();
    }
}
