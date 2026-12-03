export class PropGen {
  private state: number;

  constructor(seed = 0x20261203) {
    this.state = seed >>> 0 || 0x9e3779b9;
  }

  nextUint32(): number {
    let t = (this.state = (this.state + 0x6d2b79f5) >>> 0);
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0);
  }

  unit(): number {
    return this.nextUint32() / 0x100000000;
  }

  bool(): boolean {
    return (this.nextUint32() & 1) === 1;
  }

  int(min: number, max: number): number {
    if (min >= max) return min;
    return min + Math.floor(this.unit() * (max - min + 1));
  }

  float(min: number, max: number): number {
    return min + this.unit() * (max - min);
  }

  pick<T>(items: readonly T[]): T {
    return items[this.int(0, items.length - 1)];
  }

  stringFrom(alphabet: string, minLen: number, maxLen: number): string {
    const len = this.int(minLen, maxLen);
    let out = '';
    for (let i = 0; i < len; i += 1) {
      out += alphabet[this.int(0, alphabet.length - 1)];
    }
    return out;
  }

  text(maxLen = 40): string {
    return this.stringFrom(
      'abcXYZ0123456789 áéíóúãõç-_,.:;|\'"\\{}[]()<>/?!@#$\n\t',
      0,
      maxLen,
    );
  }
}

export interface ForAllOptions<T> {
  iterations?: number;
  seed?: number;
  edgeCases?: readonly T[];
}

export function forAll<T>(
  name: string,
  generator: (gen: PropGen) => T,
  assertion: (sample: T) => void,
  options: ForAllOptions<T> = {},
): void {
  const { iterations = 200, seed = 0x20261203, edgeCases = [] } = options;
  const runCase = (sample: T, tag: string) => {
    try {
      assertion(sample);
    } catch (err) {
      const detail = err instanceof Error ? err.message : String(err);
      throw new Error(
        `Propriedade "${name}" falhou em ${tag} (seed=0x${seed.toString(16)}). Contraexemplo: ${JSON.stringify(sample)}\n${detail}`,
      );
    }
  };

  edgeCases.forEach((sample, idx) => runCase(sample, `edge#${idx}`));
  const gen = new PropGen(seed);
  for (let i = 0; i < iterations; i += 1) {
    runCase(generator(gen), `iter#${i}`);
  }
}

export async function forAllAsync<T>(
  name: string,
  generator: (gen: PropGen) => T,
  assertion: (sample: T) => Promise<void>,
  options: ForAllOptions<T> = {},
): Promise<void> {
  const { iterations = 40, seed = 0x20261203, edgeCases = [] } = options;
  const runCase = async (sample: T, tag: string) => {
    try {
      await assertion(sample);
    } catch (err) {
      const detail = err instanceof Error ? err.message : String(err);
      throw new Error(
        `Propriedade "${name}" falhou em ${tag} (seed=0x${seed.toString(16)}). Contraexemplo: ${JSON.stringify(sample)}\n${detail}`,
      );
    }
  };

  for (let i = 0; i < edgeCases.length; i += 1) {
    await runCase(edgeCases[i], `edge#${i}`);
  }
  const gen = new PropGen(seed);
  for (let i = 0; i < iterations; i += 1) {
    await runCase(generator(gen), `iter#${i}`);
  }
}
