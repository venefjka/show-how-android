// Run with Node: node tools/generate-icon.mjs (no external packages).
// Sources are kept in this checkout; generated Android resources must not be edited by hand.
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
const root = fileURLToPath(new URL('../', import.meta.url));
const read = name => readFileSync(root + 'design-assets/icon/' + name, 'utf8');
const attrs = text => Object.fromEntries([...text.matchAll(/([\w-]+)="([^"]*)"/g)].map(m => [m[1], m[2]]));
const elements = (xml, tag) => [...xml.matchAll(new RegExp(`<${tag}\\b([^>]*?)(?:\\s*\\/>|>([\\s\\S]*?)<\\/${tag}>)`, 'g'))].map(m => ({ a: attrs(m[1]), body: m[2] || '' }));
const timeline = (e, key) => {
  const animation = elements(e.body, 'animate').find(x => x.a.attributeName === key);
  return animation ? animation.a.values.split(';') : [e.a[key]];
};
const svg = read('show-how-stack-animated-v5.svg');
const gradients = elements(svg, 'linearGradient').map(e => ({
  id: e.a.id,
  points: ['x1','y1','x2','y2'].map(k => timeline(e, k).map(Number)),
  stops: elements(e.body, 'stop').map(s => ({ offset: Number(s.a.offset), colors: timeline(s, 'stop-color') })),
}));
const paths = elements(svg, 'path').map((e, i) => ({
  name: e.a.id || `paper${i}`, data: timeline(e, 'd'), fill: e.a.fill,
  stroke: e.a.stroke, width: Number(e.a['stroke-width'] || 0),
}));
if (paths.length !== 8 || gradients.length !== 6) throw Error('Unexpected SVG structure');
for (const p of paths) {
  if (p.data.length !== 101 || p.data[0] !== p.data[100]) throw Error('Expected a closed 101-keyframe loop');
  if (p.data.some(d => d.replace(/[^MLZ]/gi, '') !== p.data[0].replace(/[^MLZ]/gi, ''))) throw Error('Path topology changed');
}
const write = (path, text) => { mkdirSync(root + path.substring(0, path.lastIndexOf('/')), {recursive:true}); writeFileSync(root + path, text); };
write('app/src/main/res/raw/paper_stack.json', JSON.stringify({gradients, paths}));
const at = (a, frame) => a[Math.min(frame, a.length - 1)];
function vector(frame, size = 288, monochrome = false) {
  return `<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:width="${size}dp" android:height="${size}dp" android:viewportWidth="108" android:viewportHeight="108">\n` + paths.map(p => {
    let fill = p.fill === 'none' ? '#00000000' : monochrome ? '#FFFFFF' : p.fill;
    const g = gradients.find(g => fill === `url(#${g.id})`);
    const paint = g ? `<aapt:attr name="android:fillColor"><gradient android:type="linear" android:startX="${at(g.points[0],frame)}" android:startY="${at(g.points[1],frame)}" android:endX="${at(g.points[2],frame)}" android:endY="${at(g.points[3],frame)}">${g.stops.map(s=>`<item android:offset="${s.offset}" android:color="${at(s.colors,frame)}"/>`).join('')}</gradient></aapt:attr>` : '';
    return `  <path android:name="${p.name}" android:pathData="${at(p.data,frame)}" ${g ? '' : `android:fillColor="${fill}"`} ${p.stroke ? `android:strokeColor="${monochrome ? '#FFFFFF' : p.stroke}" android:strokeWidth="${p.width}" android:strokeLineCap="round" android:strokeLineJoin="round"` : ''}>${paint}</path>`;
  }).join('\n') + '\n</vector>\n';
}
write('app/src/main/res/drawable/ic_launcher_foreground.xml', vector(0,108));
write('app/src/main/res/drawable/ic_launcher_monochrome.xml', vector(0,108,true));
write('app/src/main/res/drawable/splash_mark.xml', vector(0));
// Platform AVD animates path geometry. Its gradients use the final open pose;
// the in-app renderer also interpolates gradient positions and stop colors.
// Android's XML inflater does not support pathType <keyframe> values.
// Fifty sequential 16 ms morphs retain the SVG timing and finish in 800 ms.
write('app/src/main/res/drawable/splash_mark_unfold.xml', `<animated-vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" android:drawable="@drawable/splash_mark">\n` + paths.map(p => `<target android:name="${p.name}"><aapt:attr name="android:animation"><set android:ordering="sequentially">${p.data.slice(50,100).map((d,i)=>`<objectAnimator android:propertyName="pathData" android:valueType="pathType" android:valueFrom="${d}" android:valueTo="${p.data[i+51]}" android:duration="16" android:interpolator="@android:interpolator/linear"/>`).join('')}</set></aapt:attr></target>`).join('\n') + '\n</animated-vector>\n');
console.log('Generated launcher vectors, splash reveal and exact loading timeline.');
