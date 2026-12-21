package borrowbox.service;

import borrowbox.contract.Rateable;
import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.exception.AuthenticationException;
import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.StorageException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Rating;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.time.LocalDate;
import java.util.ArrayList;

/**
 * Handles post-return peer ratings (1-5 stars + optional comment) and prevents duplicate ratings.
 */
public class RatingService {
    private final DataStore store;
    private final FileStorage storage;

    public RatingService(DataStore store, FileStorage storage) {
        this.store = store;
        this.storage = storage;
    }

    /**
     * Submits a 1-5 star peer rating after return confirmation and keeps store/student lists synced.
     */
    public Rating submitRating(User actor, String requestId, int stars, String comment)
            throws BorrowBoxException {
        Student rater = Student.fromUser(actor);
        if (rater == null) {
            throw new AuthenticationException("Only students can submit ratings.");
        }
        BorrowRequest request = store.findRequestById(requestId);
        if (request == null) {
            throw new BusinessRuleException("Borrow request '" + requestId + "' was not found.");
        }
        if (request.getStatus() != RequestStatus.RETURNED) {
            throw new BusinessRuleException("Ratings can only be submitted after return is confirmed.");
        }

        String fromId = actor.getUserId();
        String toId;
        if (fromId.equals(request.getBorrowerId())) {
            toId = request.getOwnerId();
        } else if (fromId.equals(request.getOwnerId())) {
            toId = request.getBorrowerId();
        } else {
            throw new AuthenticationException("Only the borrower or owner can rate this transaction.");
        }

        if (hasRated(request.getRequestId(), fromId)) {
            throw new BusinessRuleException("You have already rated this transaction.");
        }

        Student target = store.findStudentById(toId);
        if (target == null) {
            throw new BusinessRuleException("Target student '" + toId + "' was not found.");
        }

        Rating rating = new Rating(
                store.nextRatingId(),
                request.getRequestId(),
                fromId,
                toId,
                stars,
                comment,
                LocalDate.now());

        Rateable rateableTarget = target;
        rateableTarget.addRating(rating);
        store.addRating(rating);
        try {
            storage.save(store);
        } catch (StorageException ex) {
            store.removeRating(rating);
            target.removeRating(rating);
            throw ex;
        }
        return rating;
    }

    /**
     * Returns true if the given student has already rated the given request.
     */
    public boolean hasRated(String requestId, String fromStudentId) {
        if (requestId == null || fromStudentId == null) {
            return false;
        }
        for (Rating rating : store.getRatings()) {
            if (rating.getRequestId().equals(requestId)
                    && rating.getFromStudentId().equals(fromStudentId)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Returns a defensive copy of all ratings received by the given student.
     */
    public ArrayList<Rating> getRatingsReceived(String studentId) {
        Student student = store.findStudentById(studentId);
        if (student == null) {
            return new ArrayList<>();
        }
        Rateable rateable = student;
        return rateable.getRatings();
    }
}
