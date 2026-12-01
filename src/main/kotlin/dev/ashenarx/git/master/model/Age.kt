package dev.ashenarx.git.master.model

enum class AgeUnit { MINUTE, HOUR, DAY, WEEK, MONTH, YEAR }

data class Age(val count: Long, val unit: AgeUnit)

internal fun ageOf(commitSeconds: Long, nowSeconds: Long): Age? {
    val minutes = (nowSeconds - commitSeconds) / SECONDS_IN_MINUTE
    val hours = minutes / MINUTES_IN_HOUR
    val days = hours / HOURS_IN_DAY

    return when {
        minutes < 1 -> null
        hours < 1 -> Age(minutes, AgeUnit.MINUTE)
        days < 1 -> Age(hours, AgeUnit.HOUR)
        days < DAYS_IN_WEEK -> Age(days, AgeUnit.DAY)
        days < DAYS_IN_MONTH -> Age(days / DAYS_IN_WEEK, AgeUnit.WEEK)
        days < DAYS_IN_YEAR -> Age(days / DAYS_IN_MONTH, AgeUnit.MONTH)
        else -> Age(days / DAYS_IN_YEAR, AgeUnit.YEAR)
    }
}

private const val SECONDS_IN_MINUTE = 60
private const val MINUTES_IN_HOUR = 60
private const val HOURS_IN_DAY = 24
private const val DAYS_IN_WEEK = 7
private const val DAYS_IN_MONTH = 30
private const val DAYS_IN_YEAR = 365
