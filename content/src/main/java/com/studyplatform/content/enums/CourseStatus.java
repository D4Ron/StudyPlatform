package com.studyplatform.content.enums;

/**
 * Lifecycle of an authored course.
 *
 * <p>Only {@link #PUBLISHED} courses are visible through the public (unauthenticated)
 * endpoints. The web client currently models exactly these two states; do not add a
 * third without a matching UI, or the catalog will silently hide courses.
 */
public enum CourseStatus {
    DRAFT,
    PUBLISHED
}
