import com.maniaccity.alcohol.AlcoholModel;
import com.maniaccity.alcohol.AlcoholModel.State;

public class AlcoholModelCheck {
    public static void main(String[] args) {
        State sober = new State(0.0, 0.0);
        check(AlcoholModel.step(sober).equals(sober), "sobriety baseline");
        State lager = AlcoholModel.drink(sober, 500, 4.5);
        State dark = AlcoholModel.drink(sober, 500, 6);
        check(lager.bac() == 0.0, "no instantaneous absorption");
        check(Math.abs(lager.pendingGrams() - 17.7525) < 1e-8, "ethanol mass conversion");
        check(peak(dark) > peak(lager), "higher ABV produces higher BAC");
        check(AlcoholModel.band(peak(lager)) == 0, "light intoxication from reference dose");
        State large = AlcoholModel.drink(sober, 500, 40);
        check(AlcoholModel.band(peak(large)) >= 3, "large dose reaches vomit band");
        State absorbed = AlcoholModel.step(large);
        State afterVomit = AlcoholModel.vomit(absorbed);
        check(afterVomit.bac() == absorbed.bac() && afterVomit.pendingGrams() < absorbed.pendingGrams(),
            "vomiting removes pending alcohol only");
        check(AlcoholModel.band(3.0) == 4, "toxic band");
        for (int i = 0; i < 10000; i++) dark = AlcoholModel.step(dark);
        check(dark.equals(sober), "sobriety returns with time");
    }

    private static double peak(State state) {
        double result = state.bac();
        for (int i = 0; i < 300; i++) {
            state = AlcoholModel.step(state);
            result = Math.max(result, state.bac());
        }
        return result;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
