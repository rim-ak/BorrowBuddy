package borrowbox.contract;

import borrowbox.exception.BusinessRuleException;
import borrowbox.model.Rating;
import java.util.ArrayList;

/**
 * Contract for entities (such as Students) that can receive peer ratings and compute an average score.
 */
public interface Rateable {
    void addRating(Rating rating) throws BusinessRuleException;

    double getAverageRating();

    int getRatingCount();

    ArrayList<Rating> getRatings();
}
