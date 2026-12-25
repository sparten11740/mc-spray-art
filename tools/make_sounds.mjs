// Writes one of the mod's sounds as a WAV to the standard output: node tools/make_sounds.mjs rattle|press|water
const RATE = 32000;
let seed = 7;

/** Noise from -1 to 1, the same on every run. */
function noise() {
  seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0;
  return seed / 2 ** 31 - 1;
}

const silence = (seconds) => new Float64Array(Math.round(seconds * RATE));

/** Adds a knock on thin metal: a tick of noise and the tones the can rings with, [frequency, loudness, seconds]. */
function knock(out, at, loudness, tones) {
  const start = Math.round(at * RATE);
  const bend = 1 + noise() * 0.03;
  for (let i = 0; start + i < out.length && i < RATE * 0.2; i++) {
    const t = i / RATE;
    let sum = noise() * 0.5 * Math.exp(-t / 0.0012);
    for (const [frequency, part, decay] of tones) {
      sum += part * Math.sin(2 * Math.PI * frequency * bend * t) * Math.exp(-t / decay);
    }
    out[start + i] += loudness * sum;
  }
}

/** A filter of one pole that lets through what is lower than the frequency. */
function lowpass(frequency) {
  const share = 1 - Math.exp(-2 * Math.PI * frequency / RATE);
  let last = 0;
  return (value) => (last += share * (value - last));
}

/** The ball in a can that is shaken five times: it hits one end, bounces, and hits the other. */
function rattle() {
  const out = silence(0.95);
  const tones = [[2350, 0.5, 0.018], [3720, 0.45, 0.014], [5480, 0.3, 0.009], [7900, 0.15, 0.006], [640, 0.25, 0.012]];
  for (let shake = 0; shake < 5; shake++) {
    const at = 0.01 + shake * 0.165 + noise() * 0.012;
    const loudness = 0.8 - shake * 0.07;
    knock(out, at, loudness, tones);
    knock(out, at + 0.028 + noise() * 0.006, loudness * 0.45, tones);
    knock(out, at + 0.082 + noise() * 0.01, loudness * 0.7, tones);
  }
  return out;
}

/** The cap pushed down: a click of plastic and the first puff. */
function press() {
  const out = silence(0.14);
  knock(out, 0.002, 0.7, [[1450, 0.5, 0.006], [2600, 0.3, 0.004]]);
  const low = lowpass(1800);
  for (let i = 0; i < out.length; i++) {
    const t = i / RATE;
    const white = noise();
    out[i] += (white - low(white)) * 0.35 * Math.min(1, t / 0.012) * Math.exp(-t / 0.035);
  }
  return out;
}

/** Water under pressure, two seconds that loop: a deep rush below, spray above, and drops that hit the wall. */
function water() {
  const long = silence(2.5);
  const [deep, deeper, body, bright] = [lowpass(420), lowpass(420), lowpass(2600), lowpass(900)];
  const swell = lowpass(9);
  for (let i = 0; i < long.length; i++) {
    const white = noise();
    const mid = body(white);
    long[i] = (deeper(deep(white)) * 2.2 + (mid - bright(mid)) * 0.8 + (white - mid) * 0.12) * (1 + swell(noise()) * 6);
  }
  for (let drop = 0; drop < 90; drop++) {
    knock(long, (noise() + 1) * 1.2, 0.06 + 0.05 * noise(), [[900 + 500 * noise(), 0.6, 0.007]]);
  }
  // The half second that is left over fades out over the start, so that the loop has no seam.
  const out = long.slice(0, 2 * RATE);
  for (let i = 0; i < RATE / 2; i++) {
    const part = i / (RATE / 2) * Math.PI / 2;
    out[i] = out[i] * Math.sin(part) + long[2 * RATE + i] * Math.cos(part);
  }
  return out;
}

function wav(samples, peak) {
  const loudest = samples.reduce((most, value) => Math.max(most, Math.abs(value)), 0);
  const bytes = Buffer.alloc(44 + samples.length * 2);
  bytes.write("RIFF", 0);
  bytes.writeUInt32LE(36 + samples.length * 2, 4);
  bytes.write("WAVEfmt ", 8);
  bytes.writeUInt32LE(16, 16);
  bytes.writeUInt16LE(1, 20);
  bytes.writeUInt16LE(1, 22);
  bytes.writeUInt32LE(RATE, 24);
  bytes.writeUInt32LE(RATE * 2, 28);
  bytes.writeUInt16LE(2, 32);
  bytes.writeUInt16LE(16, 34);
  bytes.write("data", 36);
  bytes.writeUInt32LE(samples.length * 2, 40);
  samples.forEach((value, i) => bytes.writeInt16LE(Math.round(value / loudest * peak * 32767), 44 + i * 2));
  return bytes;
}

const sounds = { rattle: () => wav(rattle(), 0.7), press: () => wav(press(), 0.6), water: () => wav(water(), 0.8) };
const make = sounds[process.argv[2]];
if (!make) {
  throw new Error(`Name one of ${Object.keys(sounds).join(", ")}`);
}
process.stdout.write(make());
