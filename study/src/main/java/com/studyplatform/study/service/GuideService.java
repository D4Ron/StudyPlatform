package com.studyplatform.study.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyplatform.ai.AiService;
import com.studyplatform.study.dto.guide.GenerateGuideRequest;
import com.studyplatform.study.dto.guide.GuideListResponse;
import com.studyplatform.study.dto.guide.GuideResponse;
import com.studyplatform.study.entity.Document;
import com.studyplatform.study.entity.StudyGuide;
import com.studyplatform.study.entity.Topic;
import com.studyplatform.core.event.LearningActivityEvent;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.study.repository.StudyGuideRepository;
import com.studyplatform.study.repository.TopicRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class GuideService {

    private final StudyGuideRepository guideRepository;
    private final TopicRepository topicRepository;
    private final DocumentService documentService;
    private final AiService aiService;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    /** What a generation request is allowed to draw on, once both have been checked. */
    public record Sources(Topic topic, Document document) {}

    /**
     * Resolves the topic and document a generation request names, refusing either one
     * the caller could not open directly.
     *
     * <p>Generation reads a document in order to summarise it, so it is held to the
     * same rule as a download. It used to look both up by id alone: anyone holding the
     * id of another student's private upload could have it read into a guide of their
     * own, and could attach someone else's topic to it while they were at it.
     *
     * <p>Public so the controller can call it before queueing the job. Checked inside
     * the job too, but a refusal that arrives as a failed background task, seconds
     * later, is a worse answer than a 403 on the request that caused it.
     */
    public Sources authorizeSources(User user, GenerateGuideRequest request) {
        Topic topic = null;
        if (request.getTopicId() != null) {
            topic = topicRepository.findById(request.getTopicId())
                    .filter(t -> !t.isDeleted())
                    .orElseThrow(() -> ApiException.notFound("Topic not found"));
            if (!topic.getUser().getId().equals(user.getId())) {
                throw ApiException.forbidden("You do not own this topic");
            }
        }

        Document document = request.getDocumentId() == null
                ? null
                : documentService.authorizedEntity(request.getDocumentId(), user.getId());

        return new Sources(topic, document);
    }

    @Transactional
    public GuideResponse generate(User user, GenerateGuideRequest request) {
        Sources sources = authorizeSources(user, request);
        Topic topic = sources.topic();
        Document document = sources.document();
        String storageKey = document != null ? document.getStorageKey() : null;

        boolean broad = request.getSpecificConcept() == null || request.getSpecificConcept().isBlank();

        log.info("Generating guide for user {} — topic: {}, level: {}, broad: {}",
                user.getEmail(), request.getTopic(), request.getExpertiseLevel(), broad);

        JsonNode guideJson = aiService.generateGuide(
                request.getTopic(),
                request.getExpertiseLevel(),
                request.getSpecificConcept(),
                storageKey);

        String title = guideJson.has("title")
                ? guideJson.get("title").asText()
                : request.getTopic();

        int estimatedMinutes = guideJson.has("totalEstimatedMinutes")
                ? guideJson.get("totalEstimatedMinutes").asInt()
                : 60;

        StudyGuide guide = StudyGuide.builder()
                .user(user)
                .topic(topic)
                .document(document)
                .title(title)
                .specificConcept(request.getSpecificConcept())
                .expertiseLevel(request.getExpertiseLevel())
                .broadOverview(broad)
                .content(guideJson.toString())
                .totalEstimatedMinutes(estimatedMinutes)
                .build();

        guide = guideRepository.save(guide);
        log.info("Guide saved: {} ({})", guide.getTitle(), guide.getId());

        eventPublisher.publishEvent(new LearningActivityEvent.StudyGuideGenerated(
                user.getId(), guide.getId(), request.getTopicId(),
                topic != null ? topic.getName() : null));

        return toFullResponse(guide);
    }

    /**
     * Translates a guide into another language, saved as a separate guide so the
     * original is never overwritten.
     *
     * <p>The AI response goes through the same defensive parser as every other call,
     * and the translated content is only accepted if it still parses — a mangled
     * translation must not replace readable material.
     */
    @Transactional
    public GuideResponse translate(User user, UUID guideId, String targetLanguage) {
        String language = normaliseLanguage(targetLanguage);

        StudyGuide source = guideRepository.findById(guideId)
                .orElseThrow(() -> ApiException.notFound("Guide not found"));

        if (!source.getUser().getId().equals(user.getId())) {
            throw ApiException.forbidden("You do not have access to this guide");
        }

        log.info("Translating guide {} to {}", guideId, language);

        JsonNode translated = aiService.translateGuide(source.getContent(), language);

        if (!translated.hasNonNull("title")) {
            throw ApiException.badRequest(
                    "The translation came back unreadable. Please try again.");
        }

        StudyGuide copy = StudyGuide.builder()
                .user(user)
                .topic(source.getTopic())
                .document(source.getDocument())
                .title(translated.get("title").asText())
                .specificConcept(source.getSpecificConcept())
                .expertiseLevel(source.getExpertiseLevel())
                .broadOverview(source.isBroadOverview())
                .content(translated.toString())
                .totalEstimatedMinutes(source.getTotalEstimatedMinutes())
                .build();

        copy = guideRepository.save(copy);
        log.info("Translated guide saved: {} ({})", copy.getTitle(), copy.getId());

        return toFullResponse(copy);
    }

    private String normaliseLanguage(String lang) {
        if (lang == null) {
            throw ApiException.badRequest("A target language is required.");
        }
        return switch (lang.toLowerCase()) {
            case "fr" -> "français";
            case "en" -> "English";
            default -> throw ApiException.badRequest("Unsupported language: " + lang);
        };
    }

    public List<GuideListResponse> listByUser(UUID userId) {
        return guideRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toListResponse)
                .toList();
    }

    public GuideResponse getById(UUID guideId, UUID userId) {
        StudyGuide guide = guideRepository.findById(guideId)
                .orElseThrow(() -> ApiException.notFound("Guide not found"));

        if (!guide.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("You do not have access to this guide");
        }

        return toFullResponse(guide);
    }

    public StudyGuide getEntity(UUID guideId) {
        return guideRepository.findById(guideId)
                .orElseThrow(() -> ApiException.notFound("Guide not found"));
    }

    @Transactional
    public void delete(UUID guideId, UUID userId) {
        StudyGuide guide = guideRepository.findById(guideId)
                .orElseThrow(() -> ApiException.notFound("Guide not found"));

        if (!guide.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("You do not have access to this guide");
        }

        guideRepository.delete(guide);
        log.info("Guide deleted: {}", guideId);
    }

    private GuideResponse toFullResponse(StudyGuide guide) {
        JsonNode contentNode;
        try {
            contentNode = objectMapper.readTree(guide.getContent());
        } catch (Exception e) {
            contentNode = objectMapper.createObjectNode();
        }

        return GuideResponse.builder()
                .id(guide.getId())
                .title(guide.getTitle())
                .topic(guide.getTopic() != null ? guide.getTopic().getName() : null)
                .specificConcept(guide.getSpecificConcept())
                .expertiseLevel(guide.getExpertiseLevel().name())
                .broadOverview(guide.isBroadOverview())
                .content(contentNode)
                .totalEstimatedMinutes(guide.getTotalEstimatedMinutes())
                .documentId(guide.getDocument() != null ? guide.getDocument().getId() : null)
                .createdAt(guide.getCreatedAt())
                .build();
    }

    private GuideListResponse toListResponse(StudyGuide guide) {
        int moduleCount = 0;
        try {
            JsonNode content = objectMapper.readTree(guide.getContent());
            if (content.has("modules")) {
                moduleCount = content.get("modules").size();
            }
        } catch (Exception ignored) {}

        return GuideListResponse.builder()
                .id(guide.getId())
                .title(guide.getTitle())
                .topic(guide.getTopic() != null ? guide.getTopic().getName() : null)
                .expertiseLevel(guide.getExpertiseLevel().name())
                .totalEstimatedMinutes(guide.getTotalEstimatedMinutes())
                .moduleCount(moduleCount)
                .createdAt(guide.getCreatedAt())
                .build();
    }
}
