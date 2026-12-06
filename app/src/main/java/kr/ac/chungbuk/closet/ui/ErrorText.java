package kr.ac.chungbuk.closet.ui;

import kr.ac.chungbuk.closet.api.ClosetApi;

import java.net.SocketTimeoutException;

/**
 * User-facing error text for the UI screens. Branches only on error.code.
 * Messages match the server defaults unified in closet-server PR #24 (src/lib/errors.ts DEFAULT_MESSAGE).
 */
public final class ErrorText {
    public static final String NETWORK = "서버 응답을 확인하지 못했어요. 연결을 확인한 뒤 다시 시도해 주세요.";
    public static final String UNKNOWN = "서버에 연결하지 못했어요. 잠시 후 다시 시도해 주세요.";
    /** Same text as R.string.server_response_timeout used by U1·U4·U10. */
    public static final String TIMEOUT = "서버 응답이 늦어지고 있어요. 잠시 후 다시 시도해 주세요.";

    private ErrorText() {}

    public static String forCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        switch (code) {
            case "INVALID_FIELD": return "요청 형식이 올바르지 않습니다";
            case "OUT_OF_RANGE": return "측정값이 허용 범위를 벗어났습니다";
            case "STALE_PACKET": return "측정 시각이 너무 오래되었거나 미래입니다";
            case "UNAUTHORIZED": return "다시 시작해 주세요";
            case "FORBIDDEN": return "권한이 없습니다";
            case "UNKNOWN_SENSOR": return "등록되지 않은 센서입니다";
            case "NOT_FOUND": return "찾을 수 없습니다";
            case "REQUEST_ID_CONFLICT": return "같은 요청 번호로 다른 내용을 보냈습니다";
            case "FEEDBACK_ALREADY_DONE": return "오늘은 이미 피드백을 보냈어요";
            case "INSUFFICIENT_POINTS": return "포인트가 부족해요";
            case "OUT_OF_STOCK": return "지금은 교환할 수 없는 품목이에요";
            case "REQUEST_LIMIT_EXCEEDED": return "자주 바꾸면 추천이 오히려 정확해지지 않아요. 이번 주는 여기까지 반영했어요, 다음 주 월요일에 다시 알려 주세요";
            case "REQUEST_DISABLED": return "지금은 받지 않는 요청이에요";
            case "REQUEST_ALREADY_REVIEWED": return "이미 처리된 요청입니다";
            case "SENSOR_READ_FAIL": return "센서 값을 읽지 못했어요. 다시 시도해 주세요";
            case "WEAK_SIGNAL": return "센서에 더 가까이 가 주세요";
            case "STUDENT_ID_TAKEN": return "이미 다른 계정에 등록된 학번이에요";
            case "LOGIN_LOCKED": return "PIN을 여러 번 틀려서 10분 동안 로그인할 수 없어요";
            case "INTERNAL": return "잠시 후 다시 시도해 주세요";
            case "SERVER_UNCONFIGURED": return "앱 빌드에 API 서버 주소를 설정해 주세요.";
            default: return UNKNOWN;
        }
    }

    /** error.code of an API failure, or null for network and parsing errors. */
    public static String code(Exception e) {
        return e instanceof ClosetApi.ApiFailure ? ((ClosetApi.ApiFailure) e).code : null;
    }

    public static String forError(Exception e) {
        if (e instanceof SocketTimeoutException) {
            return TIMEOUT;
        }
        if (e instanceof ClosetApi.ApiFailure) {
            return forCode(((ClosetApi.ApiFailure) e).code);
        }
        return NETWORK;
    }

    /** True for 401: the stored token is not valid on this server any more. */
    public static boolean isUnauthorized(Exception e) {
        return e instanceof ClosetApi.ApiFailure && ((ClosetApi.ApiFailure) e).status == 401;
    }

    /** True when the same request should be sent again with the same request_id. */
    public static boolean keepForRetry(Exception e) {
        if (!(e instanceof ClosetApi.ApiFailure)) {
            return true;
        }
        ClosetApi.ApiFailure failure = (ClosetApi.ApiFailure) e;
        return failure.retryable() || "UNAUTHORIZED".equals(failure.code);
    }
}
