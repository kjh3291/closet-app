package kr.ac.chungbuk.closet.onboarding;

public final class ProfileInput {
    public enum BmiBand { THIN, NORMAL, HEAVY }
    public enum Style { CASUAL, MINIMAL, STREET, SPORTY }

    public static BmiBand bmiBand(double heightCm, double weightKg) {
        // Compare without division at the two thresholds to avoid decimal boundary rounding.
        double bmiNumerator = weightKg * 10_000;
        double heightSquared = heightCm * heightCm;
        if (!Double.isFinite(bmiNumerator) || !Double.isFinite(heightSquared)
                || bmiNumerator <= 0 || heightCm <= 0 || heightSquared <= 0) {
            throw new IllegalArgumentException("키와 체중을 확인해 주세요.");
        }
        if (bmiNumerator < 18.5 * heightSquared) {
            return BmiBand.THIN;
        }
        return bmiNumerator < 25 * heightSquared ? BmiBand.NORMAL : BmiBand.HEAVY;
    }

    private ProfileInput() {}
}
