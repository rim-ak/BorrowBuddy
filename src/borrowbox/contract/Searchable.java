package borrowbox.contract;

/**
 * Contract for catalog items that support text search matching.
 */
public interface Searchable {
    boolean matchesQuery(String query);
}
