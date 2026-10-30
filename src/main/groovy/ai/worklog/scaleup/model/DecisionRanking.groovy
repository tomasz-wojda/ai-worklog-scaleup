package ai.worklog.scaleup.model

class DecisionRanking {
    static final Map<String, Integer> PRIORITY_WEIGHT = [
        blocker: 5, highest: 5, critical: 5, high: 4, medium: 3, normal: 3, low: 2, lowest: 1
    ]

    static int weight(String priority) {
        PRIORITY_WEIGHT[(priority ?: '').toLowerCase()] ?: 3
    }

    static List<Map> rank(List<Map> items) {
        items.collect { Map item ->
            Map ranked = new LinkedHashMap(item)
            ranked.score = (item.stops as int) * weight(item.priority?.toString())
            ranked
        }.sort { Map a, Map b ->
            int byScore = ((b.score as int) <=> (a.score as int))
            if (byScore != 0) {
                return byScore
            }
            int byAge = ((b.age_seconds as long) <=> (a.age_seconds as long))
            if (byAge != 0) {
                return byAge
            }
            "${a.ticket}/${a.id}" <=> "${b.ticket}/${b.id}"
        }
    }

    static long medianAgeSeconds(List<Map> items) {
        if (!items) {
            return 0L
        }
        List<Long> ages = items.collect { it.age_seconds as long }.sort()
        int middle = ages.size().intdiv(2)
        ages.size() % 2 == 1 ? ages[middle] : (long) ((ages[middle - 1] + ages[middle]) / 2)
    }

    static String humanAge(long seconds) {
        if (seconds < 90) {
            return 'now'
        }
        if (seconds < 5400) {
            return "${Math.round(seconds / 60d)} min"
        }
        if (seconds < 172800) {
            return "${Math.round(seconds / 3600d)} h"
        }
        "${Math.round(seconds / 86400d)} d"
    }
}
