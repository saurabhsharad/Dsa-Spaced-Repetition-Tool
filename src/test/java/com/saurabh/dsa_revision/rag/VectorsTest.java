package com.saurabh.dsa_revision.rag;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class VectorsTest {

    @Test
    void bytesRoundTrip() {
        float[] v = {0.25f, -1.5f, 3.0f, 0f};
        assertThat(Vectors.fromBytes(Vectors.toBytes(v))).containsExactly(v);
    }

    @Test
    void cosineOfKnownVectors() {
        assertThat(Vectors.cosine(new float[]{1, 0}, new float[]{1, 0})).isCloseTo(1.0, within(1e-9));
        assertThat(Vectors.cosine(new float[]{1, 0}, new float[]{0, 1})).isCloseTo(0.0, within(1e-9));
        assertThat(Vectors.cosine(new float[]{1, 1}, new float[]{-1, -1})).isCloseTo(-1.0, within(1e-9));
        assertThat(Vectors.cosine(new float[]{0, 0}, new float[]{1, 1})).isZero();
    }
}
