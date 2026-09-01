package com.studyplatform.ai;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * Assembles the ai-generation module.
 *
 * <p>All LLM access, and the only module that references a vendor SDK.
 *
 * <p>Not switchable: every feature depends on it, so disabling it would leave nothing
 * able to start.
 */
@Configuration
@ComponentScan("com.studyplatform.ai")
public class AiGenerationModule {
}
