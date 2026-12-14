package com.example.crophud.command;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * 명령 자동 완성. 26.4에서 {@code SharedSuggestionProvider}가 없어져 버전과 관계없이 쓰도록 직접 만든다.
 * 입력한 글자로 시작하거나, 단어(공백·밑줄·점·빗금 뒤)가 그 글자로 시작하는 항목을 보여 준다.
 */
public final class CommandSuggest {

    private CommandSuggest() {
    }

    public static CompletableFuture<Suggestions> suggest(Iterable<String> values, SuggestionsBuilder builder) {
        return suggest(java.util.stream.StreamSupport.stream(values.spliterator(), false), builder);
    }

    public static CompletableFuture<Suggestions> suggest(Stream<String> values, SuggestionsBuilder builder) {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        values.filter(value -> matches(typed, value.toLowerCase(Locale.ROOT))).forEach(builder::suggest);
        return builder.buildFuture();
    }

    static boolean matches(String typed, String value) {
        if (value.startsWith(typed)) {
            return true;
        }
        for (int i = 0; i < value.length() - 1; i++) {
            char c = value.charAt(i);
            if ((c == ' ' || c == '_' || c == '.' || c == '/') && value.startsWith(typed, i + 1)) {
                return true;
            }
        }
        return false;
    }
}
