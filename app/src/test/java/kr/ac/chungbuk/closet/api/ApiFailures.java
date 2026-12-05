package kr.ac.chungbuk.closet.api;

/** Test helper: ApiFailure's constructor is package-private. */
public final class ApiFailures {
    private ApiFailures() {}

    public static ClosetApi.ApiFailure of(int status, String code) {
        return new ClosetApi.ApiFailure(status, code);
    }
}
