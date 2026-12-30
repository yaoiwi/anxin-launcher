package io.github.yaoiwi.anxinlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

/** v1.1.4：头像/药物照片采样率纯逻辑测试 */
class ElderPhotoDecodeTest {

    @Test
    fun largeCameraPhotoDownsampledToPowerOfTwo() {
        assertEquals(16, ElderPhotoDecode.sampleSize(4000, 3000, 192))
        assertEquals(16, ElderPhotoDecode.sampleSize(3000, 4000, 192))
        assertEquals(8, ElderPhotoDecode.sampleSize(3000, 4000, 256))
        assertEquals(4, ElderPhotoDecode.sampleSize(1024, 768, 192))
    }

    @Test
    fun smallOrInvalidDimensionsKeepOriginalSample() {
        assertEquals(1, ElderPhotoDecode.sampleSize(192, 192, 192))
        assertEquals(1, ElderPhotoDecode.sampleSize(200, 100, 192))
        assertEquals(1, ElderPhotoDecode.sampleSize(0, 1000, 192))
        assertEquals(1, ElderPhotoDecode.sampleSize(1000, -1, 192))
        assertEquals(1, ElderPhotoDecode.sampleSize(1000, 1000, 0))
    }
}
