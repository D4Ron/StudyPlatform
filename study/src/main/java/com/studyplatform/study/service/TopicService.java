package com.studyplatform.study.service;

import com.studyplatform.study.dto.topic.CreateTopicRequest;
import com.studyplatform.study.dto.topic.TopicResponse;
import com.studyplatform.study.entity.Topic;
import com.studyplatform.core.entity.User;
import com.studyplatform.core.exception.ApiException;
import com.studyplatform.study.repository.TopicRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TopicService {

    private final TopicRepository topicRepository;

    @Transactional
    public TopicResponse create(User user, CreateTopicRequest request) {
        if (topicRepository.existsByUserIdAndNameIgnoreCaseAndDeletedFalse(
                user.getId(), request.getName())) {
            throw ApiException.conflict("You already have a topic named '" + request.getName() + "'");
        }

        Topic topic = Topic.builder()
                .user(user)
                .name(request.getName().trim())
                .specificity(request.getSpecificity())
                .build();

        return toResponse(topicRepository.save(topic));
    }

    public List<TopicResponse> listByUser(UUID userId) {
        return topicRepository.findByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    public TopicResponse getById(UUID topicId, UUID userId) {
        Topic topic = topicRepository.findById(topicId)
                .filter(t -> !t.isDeleted())
                .orElseThrow(() -> ApiException.notFound("Topic not found"));

        if (!topic.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("You do not own this topic");
        }
        return toResponse(topic);
    }

    /**
     * Removes a topic.
     *
     * <p>Soft, not hard. A row that simply disappears cannot be reported to the
     * student's other devices, and the first of them to sync would push the topic
     * straight back — a deletion that undoes itself. The tombstone is what makes the
     * removal travel.
     */
    @Transactional
    public void delete(UUID topicId, UUID userId) {
        Topic topic = topicRepository.findById(topicId)
                .filter(t -> !t.isDeleted())
                .orElseThrow(() -> ApiException.notFound("Topic not found"));

        if (!topic.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("You do not own this topic");
        }

        topic.setDeleted(true);
        topic.setDeletedAt(java.time.Instant.now());
        topicRepository.save(topic);
    }

    private TopicResponse toResponse(Topic topic) {
        return TopicResponse.builder()
                .id(topic.getId())
                .name(topic.getName())
                .specificity(topic.getSpecificity())
                .createdAt(topic.getCreatedAt())
                .build();
    }
}
