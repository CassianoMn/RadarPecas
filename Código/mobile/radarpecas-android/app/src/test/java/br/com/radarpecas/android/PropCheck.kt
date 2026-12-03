package br.com.radarpecas.android

import kotlin.random.Random

class PropGen(seed: Long) {
    private val rng = Random(seed)

    fun bool(): Boolean = rng.nextBoolean()
    fun int(min: Int, max: Int): Int = if (min >= max) min else rng.nextInt(min, max + 1)
    fun double(min: Double, max: Double): Double = min + rng.nextDouble() * (max - min)
    fun <T> pick(items: List<T>): T = items[int(0, items.lastIndex)]

    fun stringFrom(alphabet: String, minLen: Int, maxLen: Int): String {
        val len = int(minLen, maxLen)
        return buildString(len) {
            repeat(len) { append(alphabet[int(0, alphabet.lastIndex)]) }
        }
    }

    fun text(maxLen: Int = 40): String = stringFrom(
        "abcXYZ0123456789 áéíóúãõç-_,.:;|'\"\\{}[]()<>/?!@#$\n\t",
        0,
        maxLen,
    )
}

object PropCheck {
    const val DEFAULT_SEED = 0x2026_1203L

    fun <T> forAll(
        name: String,
        generator: (PropGen) -> T,
        assertion: (T) -> Unit,
        iterations: Int = 200,
        edgeCases: List<T> = emptyList(),
        seed: Long = DEFAULT_SEED,
    ) {
        edgeCases.forEachIndexed { idx, sample ->
            runCase(name, sample, "edge#$idx", seed, assertion)
        }
        val gen = PropGen(seed)
        repeat(iterations) { idx ->
            runCase(name, generator(gen), "iter#$idx", seed, assertion)
        }
    }

    private fun <T> runCase(
        name: String,
        sample: T,
        tag: String,
        seed: Long,
        assertion: (T) -> Unit,
    ) {
        try {
            assertion(sample)
        } catch (t: Throwable) {
            throw AssertionError(
                "Propriedade '$name' violada em $tag (seed=0x${seed.toString(16)}). Contraexemplo: $sample\nErro: ${t.message}",
                t,
            )
        }
    }
}
