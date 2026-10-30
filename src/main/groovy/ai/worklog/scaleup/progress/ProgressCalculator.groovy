package ai.worklog.scaleup.progress

class ProgressCalculator {
    static final LinkedHashMap<String, Integer> WEIGHTS = [
        intake: 10,
        research: 25,
        innovate: 10,
        plan: 15,
        execute: 25,
        verify: 10,
        closeout: 5
    ]

    static Map calculate(String phase, double fraction, List<String> unknownChecks = []) {
        String current = WEIGHTS.containsKey(phase) ? phase : 'intake'
        double bounded = Math.max(0d, Math.min(1d, fraction))
        double base = 0
        for (String name : WEIGHTS.keySet()) {
            if (name == current) {
                break
            }
            base += WEIGHTS[name]
        }
        double value = base + WEIGHTS[current] * bounded
        int percent = (int) Math.floor(value + 1e-9)
        String cappedReason = null
        if (unknownChecks && percent > 99) {
            percent = 99
            cappedReason = unknownChecks.join(', ')
        } else if (unknownChecks && percent == 99) {
            cappedReason = unknownChecks.join(', ')
        }
        [
            percent: percent,
            phase_base: base,
            phase_fraction: bounded,
            capped_reason: cappedReason
        ]
    }
}
