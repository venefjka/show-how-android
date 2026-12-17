import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read = p => readFileSync(new URL('../' + p, import.meta.url), 'utf8');
const model = JSON.parse(read('app/src/main/res/raw/paper_stack.json'));
const numbers = path => [...path.matchAll(/-?\d+(?:\.\d+)?/g)].map(m => Number(m[0]));

test('all frames fit the splash safe circle and morph without changing topology', () => {
  for (const path of model.paths) {
    assert.equal(path.data.length, 101);
    assert.equal(path.data[0], path.data[100]);
    for (const frame of path.data) {
      assert.equal(frame.replace(/[^MLZ]/g, ''), path.data[0].replace(/[^MLZ]/g, ''));
      const xy = numbers(frame);
      for (let i=0;i<xy.length;i+=2) assert.ok(Math.hypot(xy[i]-54,xy[i+1]-54) < 36);
    }
  }
});

test('compression changes geometry and lighting, then restores the open pose', () => {
  assert.notEqual(model.paths[4].data[0], model.paths[4].data[50]);
  const y = model.paths[4].data.map(d => numbers(d).filter((_,i)=>i%2));
  const height = points => Math.max(...points)-Math.min(...points);
  assert.ok(height(y[50]) < height(y[0]));
  assert.ok(model.gradients.some(g=>g.points.some(a=>a.length===101 && a[0]!==a[50])));
  for(const g of model.gradients) {
    for(const points of g.points) assert.equal(points[0],points.at(-1));
    for(const stop of g.stops) assert.equal(stop.colors[0],stop.colors.at(-1));
  }
});

test('system reveal ends at exactly the same geometry as the loading/launcher mark', () => {
  const reveal = read('app/src/main/res/drawable/splash_mark_unfold.xml');
  const still = read('app/src/main/res/drawable/splash_mark.xml');
  for(const path of model.paths) {
    assert.ok(reveal.includes(`android:valueFrom="${path.data[50]}"`));
    assert.ok(reveal.includes(`android:valueTo="${path.data[0]}"`));
    assert.ok(still.includes(`android:pathData="${path.data[0]}"`));
  }
  assert.ok(!reveal.includes('<keyframe'));
  const sequences = [...reveal.matchAll(/<set android:ordering="sequentially">(.*?)<\/set>/g)];
  assert.equal(sequences.length, 8);
  for (const [, sequence] of sequences) {
    const durations = [...sequence.matchAll(/android:duration="(\d+)"/g)].map(m => Number(m[1]));
    assert.equal(durations.length, 50);
    assert.equal(durations.reduce((sum, duration) => sum + duration, 0), 800);
  }
});

