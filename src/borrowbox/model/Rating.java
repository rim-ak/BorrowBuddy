package borrowbox.model;

import borrowbox.exception.ValidationException;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * Immutable peer rating submitted after a completed borrow transaction.
 */
public class Rating implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String ratingId;
    private final String requestId;
    private final String fromStudentId;
    private final String toStudentId;
    private final int stars;
    private final String comment;
    private final LocalDate createdAt;

    public Rating(
            String ratingId,
            String requestId,
            String fromStudentId,
            String toStudentId,
            int stars,
            String comment,
            LocalDate createdAt) throws ValidationException {
        if (ratingId == null || ratingId.isBlank()) {
            throw new ValidationException("Rating ID cannot be empty.");
        }
        if (requestId == null || requestId.isBlank()) {
            throw new ValidationException("Request ID cannot be empty.");
        }
        if (fromStudentId == null || fromStudentId.isBlank() || toStudentId == null || toStudentId.isBlank()) {
            throw new ValidationException("Rater and target student IDs are required.");
        }
        if (fromStudentId.equals(toStudentId)) {
            throw new ValidationException("A student cannot rate themselves.");
        }
        if (stars < 1 || stars > 5) {
            throw new ValidationException("Star rating must be between 1 and 5.");
        }
        if (createdAt == null) {
            throw new ValidationException("Rating date is required.");
        }
        this.ratingId = ratingId.trim();
        this.requestId = requestId.trim();
        this.fromStudentId = fromStudentId.trim();
        this.toStudentId = toStudentId.trim();
        this.stars = stars;
        this.comment = comment == null ? "" : comment.trim();
        this.createdAt = createdAt;
    }

    public String getRatingId() {
        return ratingId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getFromStudentId() {
        return fromStudentId;
    }

    public String getToStudentId() {
        return toStudentId;
    }

    public int getStars() {
        return stars;
    }

    public String getComment() {
        return comment;
    }

    public LocalDate getCreatedAt() {
        return createdAt;
    }
}
