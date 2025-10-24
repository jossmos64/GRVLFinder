package be.kuleuven.gt.grvlfinder.strava.network;

/**
 * Generic callback interface for asynchronous Strava API operations.
 *
 * @param <T> Type of result returned on success
 */
public interface StravaCallback<T> {
    /**
     * Called when operation completes successfully
     * @param result The result data
     */
    void onSuccess(T result);

    /**
     * Called when operation fails
     * @param error Error message describing the failure
     */
    void onError(String error);
}