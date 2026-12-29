package com.namaplay.app.components
import org.junit.Assert.*
import org.junit.Test
class DetailsMetaAllFactsOneLineTest {
 @Test fun allFactsOneLineFaEn() {
  for (k in DetailsMetaKind.values()) assertEquals(1, detailsMetaMaxLines(k))
  assertEquals("۶.۸ IMDb", detailsMetaDisplayText("۶.۸ IMDb", true, DetailsMetaKind.Rating))
  assertEquals("9.2 IMDb · 100 votes", detailsMetaDisplayText("9.2 IMDb · 100 votes", true, DetailsMetaKind.Rating))
 }
}
