package com.tradequest.data

/** One price bar. t = start time in epoch millis (0 when unknown, e.g. simulated data). */
data class Candle(val o: Double, val h: Double, val l: Double, val c: Double, val v: Double = 0.0, val t: Long = 0L)
