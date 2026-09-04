package com.studyplatform.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * What language the model should answer in.
 *
 * <p>Nothing used to say. The prompts are written in English, so the model answered in
 * English — while the seed library is in French and the platform is built for students
 * in Lomé. A student asking about <em>la photosynthèse</em> would get a guide back in a
 * language they may not study in, which is not a cosmetic problem: it makes the feature
 * useless to the person it exists for.
 *
 * <p>Server-wide rather than per user, because this deployment serves one region and a
 * per-user preference is a bigger change than the problem warrants today. When user
 * language settings arrive, this becomes the fallback rather than the answer.
 */
@Component
public class OutputLanguage {

    private final String language;

    public OutputLanguage(@Value("${app.ai.output-language:French}") String language) {
        this.language = language;
    }

    /**
     * Appended to every system prompt.
     *
     * <p>Separate from the prompts themselves so there is exactly one place this is
     * decided — six prompts each carrying their own copy is six chances for one of them
     * to be missed, and the one that gets missed is never noticed until a user reports
     * it.
     *
     * <p>Deliberately says to keep the JSON keys as given: the response is parsed
     * against a fixed schema, and a model told to write in French will otherwise
     * helpfully translate the field names too.
     */
    public String instruction() {
        if (language == null || language.isBlank() || language.equalsIgnoreCase("English")) {
            return "";
        }
        return "\n\nIMPORTANT: Write all content for the learner in " + language
                + ". Keep every JSON key exactly as specified in English — translate the "
                + "values, never the keys.";
    }

    public String name() {
        return language;
    }
}
