package com.richard.survival.data

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VectorStoreTest {

    private fun vec(vararg values: Float): FloatArray = FloatArray(values.size).also {
        values.forEachIndexed { i, v -> it[i] = v }
    }

    @After
    fun reset() = VectorStore.clear()

    @Test
    fun cosine_orthogonalVectors_zero() {
        VectorStore.loadEmbeddings(mapOf(1 to vec(1f, 0f)))
        assertEquals(0.0, VectorStore.cosine(1, vec(0f, 1f)), 1e-6)
    }

    @Test
    fun cosine_identicalVectors_one() {
        val v = vec(1f, 2f, 3f)
        VectorStore.loadEmbeddings(mapOf(1 to v))
        assertEquals(1.0, VectorStore.cosine(1, v), 1e-6)
    }

    @Test
    fun cosine_missingId_returnsZero() {
        VectorStore.loadEmbeddings(emptyMap())
        assertEquals(0.0, VectorStore.cosine(42, vec(1f)), 1e-6)
    }

    @Test
    fun cosine_nullQuery_returnsZero() {
        VectorStore.loadEmbeddings(mapOf(1 to vec(1f, 0f)))
        assertEquals(0.0, VectorStore.cosine(1, null), 0.0)
    }

    @Test
    fun cosine_antiparallel_negativeOne() {
        VectorStore.loadEmbeddings(mapOf(1 to vec(1f, 0f)))
        assertEquals(-1.0, VectorStore.cosine(1, vec(-2f, 0f)), 1e-6)
    }

    @Test
    fun cosine_dimensionMismatch_returnsZero() {
        VectorStore.loadEmbeddings(mapOf(1 to vec(1f, 0f)))
        assertEquals(0.0, VectorStore.cosine(1, vec(1f, 0f, 0f)), 0.0)
    }

    @Test
    fun cosine_zeroNorm_returnsZero() {
        VectorStore.loadEmbeddings(mapOf(1 to vec(0f, 0f)))
        assertEquals(0.0, VectorStore.cosine(1, vec(1f, 0f)), 0.0)
    }

    @Test
    fun loadEmbeddings_replacesMap() {
        VectorStore.loadEmbeddings(mapOf(1 to vec(1f, 0f), 2 to vec(0f, 1f)))
        VectorStore.loadEmbeddings(mapOf(3 to vec(1f, 0f)))
        assertEquals(1, VectorStore.size())
        val emb = VectorStore.embeddingFor(3)
        assertTrue(emb != null && emb.contentEquals(vec(1f, 0f)))
    }
}
