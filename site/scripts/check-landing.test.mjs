import { parseCompatibility } from '../src/lib/compatibility.mjs';
import assert from 'node:assert/strict';
import { existsSync, readdirSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const SITE = join(dirname(fileURLToPath(import.meta.url)), '..');
const REPO = join(SITE, '..');
const DIST = join(SITE, 'dist');
const built = existsSync(join(DIST, 'index.html'));
const skip = built ? false : 'dist/index.html is missing; run npm run build first';

const FORBIDDEN = [/production[- ]ready/i, /\bnow published\b/i, /full kotlin support/i, /supports (all|every) kotlin/i];

const decode = (text) =>
  text
    .replace(/<[^>]*>/g, '')
    .replace(/&#x26;/g, '&')
    .replace(/&#x3C;/g, '<')
    .replace(/&#x3E;/g, '>')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;|&#x27;/g, "'");

const html = () => readFileSync(join(DIST, 'index.html'), 'utf8');
const body = () => html().replace(/<script\b[\s\S]*?<\/script>/gi, '').replace(/<style\b[\s\S]*?<\/style>/gi, '');

test('the landing page has exactly one h1', { skip }, () => {
  assert.equal(body().match(/<h1\b/g)?.length, 1);
});

test('the hero buttons point at routes and anchors that exist', { skip }, () => {
  const page = body();
  assert.match(page, /<a class="button" href="#see-it-run">See it run<\/a>/);
  assert.ok(page.includes('id="see-it-run"'));
  assert.ok(!/>\s*What is supported\s*</.test(/<header class="hero">[\s\S]*?<\/header>/.exec(page)[0]));
  for (const [label, route] of [['Get started', 'usage']]) {
    const link = new RegExp(`<a\\b[^>]*href="([^"]*)"[^>]*>\\s*${label}\\s*<`).exec(page);
    assert.ok(link, `no button labelled "${label}"`);
    assert.ok(link[1].endsWith(`/${route}/`), `${label} links to ${link[1]}`);
    assert.ok(existsSync(join(DIST, route, 'index.html')), `${route} was not built`);
  }
});

test('each code sample starts with a line that exists verbatim in its named source', { skip }, () => {
  const samples = [
    ['examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Shapes.kt', 'sealed class Shape'],
    ['examples/feature-showcase/scala-consumer/Main.scala', '  val shapes: List[Shape] = List(Circle(2.0), Rectangle(3.0, 4.0), Triangle(5.0, 6.0))'],
    ['examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Basics.kt', 'fun describePoint(p: Point): String = "Point(${p.x}, ${p.y})"'],
    ['examples/feature-showcase/scala-consumer/Main.scala', '  println(s"describePoint(p1) = ${describePoint(p1)}")'],
    ['examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/Variance.kt', 'class Box<out T>(val value: T)'],
    ['examples/feature-showcase/scala-consumer/Main.scala', '  val boxedCircleExplicit: Box[Circle] = new Box[Circle](Circle(1.0))'],
    ['examples/feature-showcase/kotlin-lib/src/main/kotlin/com/example/features/ContextParams.kt', 'context(logger: Logger)'],
    ['examples/feature-showcase/scala-consumer/Main.scala', '  given Logger = new Logger()'],
    ['kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/suspendabi-suspend-fun-triple-x-composes-correctly-with-a/Suspend.kt', 'suspend fun triple(x: Int): Int = x * 3'],
    ['kettle-coroutines-runtime/src/test/scala/halotukozak/kettle/coroutines/SuspendFlowBridgeTest.scala', '      flowOf(1, 2, 3).onEach(suspend: (v: Int) =>'],
    ['kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/reified-ktype-argument/Probe.kt', 'inline fun <reified T> isA(value: Any?): Boolean = value is T'],
    ['kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/reified-ktype-argument/Consumer.scala', '    println(isA[String]("x"))'],
    ['kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-top-level-defaults/Box.kt', '@JvmInline'],
    ['kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-top-level-defaults/Consumer.scala', '    println(greet(Box("a"), 2))'],
    ['kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/mirror-a-mirror-driven-show-derivation-for-a-data-class-and-a-sealed-hierarchy/Fixture.kt', 'data class Point(val x: Int, val y: Int)'],
    ['kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/mirror-a-mirror-driven-show-derivation-for-a-data-class-and-a-sealed-hierarchy/Consumer.scala', '    given Show[Point] = Show.derived'],
    ['kettle-testkit/src/test/resources/consumerFixtures/arrow-either-swap/EitherSwapConsumer.scala', '    val swapped: Either[Int, String] = Either.Right[Int](99).swap()'],
    ['kettle-testkit/src/test/resources/consumerFixtures/sequence-extension-import-map-toList/ExtensionImportProbe.scala', '  def numbers: Sequence[Integer] = () => java.util.List.of[Integer](1, 2, 3).iterator()'],
    ['kettle-testkit/src/test/resources/consumerFixtures/http4k-routes-vararg-handler-count/Sc1RoutesVarargProbe.scala', '    val h1 = "/r1".bind(Method.GET).to(req => Response(Status.OK, "HTTP/1.1"))'],
    ['docs/guide/usage.md', 'addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "1.0.0")'],
  ];
  const text = decode(body());
  for (const [path, firstLine] of samples) {
    assert.ok(readFileSync(join(REPO, path), 'utf8').split('\n').includes(firstLine), `${path} lost its first line`);
    assert.ok(text.includes(firstLine.trim()), `landing page does not show: ${firstLine}`);
  }
});

test('the versions strip lists every Kotlin line and Scala version of the compatibility table', { skip }, () => {
  const text = decode(body());
  const rows = readFileSync(join(REPO, 'docs/COMPATIBILITY.md'), 'utf8')
    .split('\n')
    .filter((line) => /^\| `\d/.test(line))
    .map((line) => line.split('|').map((cell) => cell.trim().replaceAll('`', '')));
  assert.ok(rows.length >= 7);
  for (const [, kotlin, , scala] of rows) {
    assert.ok(text.includes(kotlin), `missing Kotlin line ${kotlin}`);
    assert.ok(text.includes(scala), `missing Scala version ${scala}`);
  }
});

test('the versions matrix is a semantic table with a caption and scoped headers', { skip }, () => {
  const page = body();
  assert.ok((page.match(/<caption>/g) ?? []).length >= 1);
  assert.match(page, /<th scope="col">Kotlin line<\/th>/);
  assert.match(page, /<th scope="row" class="kline"/);
  assert.match(page, /<th scope="row"/);
});

test('every Scala leg of the push matrix is shown, the non-blocking one as not a support claim', { skip }, () => {
  const text = decode(body());
  const { legs } = parseCompatibility(
    readFileSync(join(REPO, 'docs/COMPATIBILITY.md'), 'utf8'),
    readFileSync(join(REPO, 'gradle.properties'), 'utf8'),
  );
  assert.ok(legs.length >= 3);
  for (const { label, leg, blocking } of legs) {
    const shown = leg === 'next' ? 'next' : label;
    assert.ok(text.includes(shown), `missing Scala leg ${label}`);
    if (!blocking) {
      assert.ok(text.includes('tracked, non-blocking'));
      assert.ok(text.includes('not a support claim'));
    }
  }
});

test('a Kotlin line without consumer-side coverage is shown as not tested', { skip }, () => {
  const { kotlin } = parseCompatibility(
    readFileSync(join(REPO, 'docs/COMPATIBILITY.md'), 'utf8'),
    readFileSync(join(REPO, 'gradle.properties'), 'utf8'),
  );
  const uncovered = kotlin.filter((line) => !line.consumerTested || !line.pluginTested).length;
  const text = decode(body());
  assert.equal(text.split('not tested').length - 1 >= uncovered, true);
});

test('the library block shows the sbt plugin and build files, not a Gradle or scala-cli file', { skip }, () => {
  const text = decode(body());
  const block = text.slice(text.indexOf('Or from a Scala build'), text.indexOf('The pipeline in detail'));
  assert.ok(block.includes('project/plugins.sbt') && block.includes('kettle-sbt-plugin'));
  assert.ok(block.includes("build.sbt") && block.includes("build.mill") && block.includes("arrow-core-jvm") && block.includes('kotlin-stdlib'));
  assert.ok(!block.includes('build.gradle.kts'));
  assert.ok(!/using dep .*kettle/i.test(text));
});

test('the headline is the chosen slogan', { skip }, () => {
  assert.equal(decode(/<h1\b[\s\S]*?<\/h1>/.exec(body())[0]).replace(/\s+/g, ' ').trim(), 'Kotlin can be TASTy');
});

test('the footer links to the unsupported constructs page', { skip }, () => {
  assert.match(body(), /href="[^"]*\/unsupported-constructs\/"/);
});

test('no claim of publication, production readiness or full support', { skip }, () => {
  const text = decode(body());
  for (const pattern of FORBIDDEN) assert.doesNotMatch(text, pattern);
});

test('the content needs no JavaScript: headings and samples are in the HTML', { skip }, () => {
  const text = decode(body());
  assert.ok(text.includes('case Circle(radius)'));
  assert.ok(!html().includes('landing-footer'), 'the made-with footer is the only footer');
  assert.ok(text.includes('made with ❤️ and coffee'));
});

test('every showcase sample has recorded output in the HTML, labelled as recorded', { skip }, () => {
  const recorded = JSON.parse(readFileSync(join(SITE, 'src/data/showcase-output.json'), 'utf8'));
  const blocks = (body().match(/<div class="run"[\s\S]*?<\/figure>/g) ?? []).filter((block) => block.includes('aria-label="Recorded output"'));
  assert.equal(blocks.length, Object.keys(recorded.examples).length);
  for (const block of blocks) {
    assert.match(block, /<details\b/, 'there is no no-JavaScript fallback');
    assert.match(block, /<button\b[^>]*\bhidden\b/, 'the Run button should stay hidden until JavaScript enables it');
  }
});

test('the run blocks carry no commit sentence', { skip }, () => {
  const text = decode(body());
  assert.ok(!text.includes('Captured at commit'));
  assert.ok(!text.includes('did not run in your browser'));
});

test('the library samples show an asserted value with a label', { skip }, () => {
  const expected = [
    'kettle-testkit/src/test/resources/consumerFixtures/arrow-either-swap/expected.check',
    'kettle-testkit/src/test/resources/consumerFixtures/http4k-routes-vararg-handler-count/expected.check',
    'kettle-testkit/src/test/resources/consumerFixtures/sequence-extension-import-map-toList/expected.check',
    'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/suspendabi-suspend-fun-triple-x-composes-correctly-with-a/expected.check',
    'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/reified-ktype-argument/expected.check',
    'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/generic-vc-top-level-defaults/expected.check',
    'kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/mirror-a-mirror-driven-show-derivation-for-a-data-class-and-a-sealed-hierarchy/expected.check',
  ].map((path) => readFileSync(join(REPO, path), 'utf8').trim());
  const blocks = (body().match(/<div class="run"[\s\S]*?<\/figure>/g) ?? []).filter((block) => block.includes('aria-label="Asserted value"'));
  assert.equal(blocks.length, 7);
  for (const block of blocks) assert.match(block, /<details\b/);
  const text = blocks.map((block) => decode(block.match(/<pre[\s\S]*?<\/pre>/)[0]).trim());
  for (const value of expected) assert.ok(text.some((shown) => shown.endsWith(value)), `expected.check value ${value} is not shown`);
});

test('the landing page has two ways in, the unsupported scala-cli one is gone, and no Where things stand section', { skip }, () => {
  const text = decode(body());
  assert.ok(text.includes('Two ways in'));
  assert.ok(!text.includes('Three ways in'));
  assert.equal(body().match(/<ul class="ways">[\s\S]*?<\/ul>/)[0].match(/<h3>/g).length, 2);
  assert.ok(!text.includes('Where things stand'));
  assert.ok(!text.includes('Manually triggered nightly builds'));
  assert.ok(!text.includes('These are published Kotlin jars'));
});

test('the footer shows the made-with line on the landing page and on a guide page, and nothing copied from elsewhere', { skip }, () => {
  for (const page of [html(), readFileSync(join(DIST, 'usage', 'index.html'), 'utf8')]) {
    const footer = /<footer class="made-footer"[\s\S]*?<\/footer>/.exec(page)?.[0];
    assert.ok(footer, 'the footer is missing');
    const text = decode(footer);
    assert.ok(text.includes('made with ❤️ and coffee'));
    assert.ok(text.includes('made by halotukozak'));
    assert.ok(text.includes('GitHub'));
    assert.match(footer, /href="https:\/\/github\.com\/halotukozak-com\/kettle"/);
    assert.match(footer, /<img class="made-logo" src="[^"]*halotukozak-logo[^"]*\.png"[^>]*alt="halotukozak"/);
    assert.ok(!/<svg class="made-logo"/.test(footer), 'the placeholder monogram is back');
    assert.ok(!text.includes('Generated with'));
    assert.ok(!/scaladoc/i.test(footer));
  }
});

test('the first recorded line of each sample is in the page', { skip }, () => {
  const recorded = JSON.parse(readFileSync(join(SITE, 'src/data/showcase-output.json'), 'utf8'));
  const text = decode(body());
  for (const { lines } of Object.values(recorded.examples)) assert.ok(text.includes(lines[0]));
});

test('dark is the default theme: the head script starts from dark and ignores the OS preference without a stored choice', { skip }, () => {
  for (const page of [html(), readFileSync(join(DIST, 'usage', 'index.html'), 'utf8')]) {
    const script = /<script>[^]*?window\.StarlightThemeProvider[\s\S]*?<\/script>/.exec(page)?.[0] ?? '';
    assert.ok(script, 'the theme provider script is missing');
    assert.match(script, /stored === null\s*\?\s*['"]dark['"]/, 'a first visit must resolve to dark');
    assert.match(script, /localStorage\.getItem\(['"]starlight-theme['"]\)/, 'a stored choice must still be read');
    assert.match(script, /prefers-color-scheme: light/, 'the explicit auto choice must still follow the OS');
  }
});

test('the theme toggle still offers dark, light and auto, with dark selected first', { skip }, () => {
  const select = /<select[\s\S]*?<\/select>/.exec(readFileSync(join(DIST, 'usage', 'index.html'), 'utf8'))?.[0] ?? '';
  const values = [...select.matchAll(/<option[^>]*value="(\w+)"/g)].map((m) => m[1]);
  assert.deepEqual(values.sort(), ['auto', 'dark', 'light']);
  assert.match(select, /<option[^>]*value="dark"[^>]*selected|<option[^>]*selected[^>]*value="dark"/);
});

test('the landing sections come in order, with one merged derive section and one versions section', { skip }, () => {
  const headings = [...body().matchAll(/<h2\b[^>]*>([\s\S]*?)<\/h2>/g)].map((m) => decode(m[1]).trim());
  assert.deepEqual(headings, [
    'Write it in Kotlin, call it from Scala',
    'Two ways in',
    'From build file to output',
    'The pipeline in detail',
    'Supported versions',
    'Known limits',
  ]);
  const text = decode(body());
  for (const gone of ['Deeper examples', 'What can be derived', 'The numbers', 'you did not write']) assert.ok(!text.includes(gone), gone);
  assert.ok(!text.includes('Tested versions in detail'), 'one versions table, no second detail table');
});

test('the Run output is laid over its Scala panel, so revealing it moves nothing', { skip }, () => {
  const css = readdirSync(join(DIST, '_astro')).filter((file) => file.endsWith('.css')).map((file) => readFileSync(join(DIST, '_astro', file), 'utf8')).join('');
  const overlay = /\.run-out\.overlay\{([^}]*)\}/.exec(css)?.[1] ?? '';
  assert.match(overlay, /position:\s*absolute/);
  assert.match(overlay, /visibility:\s*hidden/);
  assert.match(css, /\.run-out\.overlay\.on\{visibility:\s*visible/);
});

test('there is no "More language features" heading and the feature cards follow the core patterns directly', { skip }, () => {
  const page = body();
  const text = decode(page);
  assert.ok(!text.includes('More language features'));
  assert.ok(!text.includes('One card per feature'));
  assert.ok((page.match(/<li class="card[^"]*"/g) ?? []).length > 0, 'the cards are gone');
  assert.ok(page.indexOf('<ul class="cards"') > page.lastIndexOf('class="mini"', page.indexOf('<ul class="cards"')));
  assert.ok(!text.includes('Core patterns') && !page.includes('group-title'));
  assert.ok(page.includes('id="see-it-run"'));
  assert.ok(text.includes('Or from a Scala build'));
  assert.ok(!text.includes('What does not work yet') && !text.includes('How it works'));
});

test('the hero states the general promise and not the old data class line', { skip }, () => {
  const text = decode(body());
  assert.ok(text.includes('Call Kotlin from Scala 3 without wrappers or rewrites. Kettle writes the TASTy and .class patches for your Kotlin library, and scalac reads them as if the code were Scala.'));
  assert.match(html(), /<abbr class="tip"[^>]*data-tip="Typed Abstract Syntax Trees, the Scala 3 compiler(&#39;|')s tree format"[^>]*>TASTy<\/abbr>/);
  assert.ok(!text.includes('a Kotlin data class is a case class'));
});

test('scroll motion hides nothing by default: only the script-added class hides, never under reduced motion', { skip }, () => {
  const css = readdirSync(join(DIST, '_astro')).filter((file) => file.endsWith('.css')).map((file) => readFileSync(join(DIST, '_astro', file), 'utf8')).join('');
  const page = html();
  assert.match(page, /reveal-on/);
  assert.match(page, /prefers-reduced-motion: reduce/);
  assert.match(page, /IntersectionObserver/);
  const hiding = [...css.matchAll(/([^{}]*)\{[^{}]*opacity:\s*0[^{}]*\}/g)].map((m) => m[1]).filter((sel) => /\.rv/.test(sel));
  assert.ok(hiding.length > 0);
  for (const sel of hiding) assert.match(sel, /\.reveal-on/, `${sel} hides without the script class`);
  assert.match(css, /@media\s*\(prefers-reduced-motion:\s*no-preference\)\{[^]*\.reveal-on \.rv:not\(\.in\)/);
  assert.ok(!/\.run-out[^{}]*\.rv|\.rv[^{}]*\.run-out/.test(css));
});

test('only the hero pipeline animates, and only when motion is allowed; frames and cards have no border motion', { skip }, () => {
  const css = readdirSync(join(DIST, '_astro')).filter((file) => file.endsWith('.css')).map((file) => readFileSync(join(DIST, '_astro', file), 'utf8')).join('');
  const glint = css.indexOf('.pipeline .pl-glint{');
  const start = css.lastIndexOf('@media', glint);
  assert.ok(glint > 0 && css.startsWith('@media (prefers-reduced-motion:no-preference)', start), 'no motion-gated block holds the pipeline animation');
  const outside = css.slice(0, start) + css.slice(css.indexOf('@media print', start));
  for (const name of ['glint', 'arrow-pulse']) {
    assert.match(css.slice(start), new RegExp(`@keyframes ${name}\\b`), `${name} keyframes missing from the gated block`);
    assert.ok(!new RegExp(`animation(-name)?:[^;{}]*\\b${name}\\b`).test(outside), `${name} is applied outside the gated block`);
  }
  for (const gone of ['edge-turn', 'edge-draw', 'edge-settle', '@property --edge-angle', '@property --arc-a', 'rv-i', 'draw-across', 'seam-nudge', 'pipeline-drift']) {
    assert.ok(!css.includes(gone) && !html().includes(gone), `${gone} is gone`);
  }
  assert.ok(!html().includes('seam-arrow'));
  assert.match(css, /\.pl-glint\{display:none/);
  assert.equal(html().match(/class="pl-glint /g)?.length, 6);
  assert.match(css, /\.hero\.offscreen[^{]*\{animation-play-state:paused/);
  assert.ok(!/<hr\b/.test(body()), 'no horizontal rules on the landing');
});

test('the landing page is dark only and has no theme select; a guide page keeps the select', { skip }, () => {
  assert.match(html(), /<html[^>]*data-theme="dark"/);
  assert.match(html(), /const isLanding = true/);
  assert.ok(!html().includes('<starlight-theme-select'), 'the landing page offers a theme choice');
  const guide = readFileSync(join(DIST, 'usage', 'index.html'), 'utf8');
  assert.match(guide, /<starlight-theme-select/);
  assert.match(guide, /const isLanding = false/);
});

test('there is no font switcher', { skip }, () => {
  assert.ok(!/aria-label="Font"|dataset\.font|kettle-font/.test(html()));
  assert.ok(!/data-font|font-preview/.test(readFileSync(join(SITE, 'src', 'styles', 'landing.css'), 'utf8')));
});

test('landing code windows have no copy button; documentation code blocks keep theirs', { skip }, () => {
  assert.equal((html().match(/class="copy"/g) ?? []).length, 4, 'only the build-file snippets keep a copy button');
  assert.match(readFileSync(join(DIST, 'usage', 'index.html'), 'utf8'), /class="copy"/);
});

test('features are ordered by impact: six pairs, then the More features cards', { skip }, () => {
  const page = body();
  const titles = (chunk) => [...chunk.matchAll(/<h[34] class="mini-title">([^<]*)</g)].map((m) => decode(m[1]));
  const split = page.indexOf('class="vdetail more-features"');
  assert.deepEqual(titles(page.slice(0, split)), ['Sealed hierarchies, matched exhaustively', 'Context parameters', 'Coroutines', 'Reified type parameters and KType', 'Value classes', 'Mirrors and derives']);
  const cards = [...page.slice(split).split('</section>')[0].matchAll(/<li class="card[^"]*"><h3>([^<]*)</g)].map((m) => decode(m[1]));
  assert.deepEqual(cards, ['Default and named parameters', 'Top-level and extension functions', 'Delegated properties', 'Operator overloading', 'Companion factories', 'Enum classes', 'Generics with variance']);
  assert.ok(page.indexOf('id="see-it-run"') < page.indexOf('Context parameters'), 'See it run lands on the first pair');
});

test('the gutter between the windows is empty and no dots layer or keyframes remain', { skip }, () => {
  const gutters = [...html().matchAll(/<div class="seam"[^>]*>(.*?)<\/div>/g)].map((m) => m[1]);
  assert.ok(gutters.length > 0 && gutters.every((g) => g === ''), 'every gutter is empty');
  const css = readFileSync(join(SITE, 'src', 'styles', 'landing.css'), 'utf8') + readFileSync(join(SITE, 'src', 'styles', 'theme.css'), 'utf8');
  assert.ok(!/flow-dot|kettle-flow-yellow/.test(css + html()));
  const source = readFileSync(join(SITE, 'src', 'components', 'RunOutput.astro'), 'utf8');
  assert.ok(!/flow-dot|\.animate\(|getAnimations|crossing/.test(source), 'no dot animation code');
});

test('the landing has no empty title panel before the hero', { skip }, () => {
  assert.ok(!/<div class="sl-container"><\/div>/.test(html()) || /content-panel:has\(> \.sl-container:empty\)/.test(readFileSync(join(SITE, 'src', 'styles', 'landing.css'), 'utf8')));
});

test('the landing header has no search; documentation keeps it, after the site title', { skip }, () => {
  assert.ok(!/<site-search/.test(html()));
  const usage = readFileSync(join(DIST, 'usage', 'index.html'), 'utf8');
  assert.ok(usage.indexOf('class="site-title') > 0 && usage.indexOf('<site-search') > usage.indexOf('class="site-title'));
});

test('the hero no longer carries the Java interop sentence', { skip }, () => {
  assert.ok(!/Java interop/.test(html()));
});

test('the landing header is a slim bar with a nav of Docs and GitHub links, and no search or theme select', { skip }, () => {
  const header = /<header class="header[^>]*>([\s\S]*?)<\/header>/.exec(html())[1];
  assert.match(header, /<nav aria-label="Site"><a href="[^"]*\/usage\/">Docs<\/a><a href="https:\/\/github\.com\/[^"]+">GitHub<\/a><\/nav>/);
  assert.ok(!/site-search|starlight-theme-select/.test(header));
  const docsHeader = /<header class="header[^>]*>([\s\S]*?)<\/header>/.exec(readFileSync(join(DIST, 'usage', 'index.html'), 'utf8'))[1];
  assert.ok(/site-search/.test(docsHeader) && !/<nav aria-label="Site"/.test(docsHeader));
});

test('the logo slot renders only when src/assets/kettle-logo.svg exists, and never breaks the build', { skip }, () => {
  const logo = readFileSync(join(SITE, 'src', 'components', 'Logo.astro'), 'utf8');
  assert.match(logo, /import\.meta\.glob/);
  const asset = join(SITE, 'src', 'assets', 'kettle-logo.svg');
  assert.equal(html().includes('class="kettle-logo"'), existsSync(asset));
});

test('scrolling stays calm: reveal only fades, nothing is scroll-linked except the progress line', { skip }, () => {
  const css = readdirSync(join(DIST, '_astro')).filter((file) => file.endsWith('.css')).map((file) => readFileSync(join(DIST, '_astro', file), 'utf8')).join('');
  const hidden = /\.reveal-on \.rv:not\(\.in\)\{([^}]*)\}/.exec(css)[1];
  assert.ok(!/transform/.test(hidden), 'unrevealed content is only transparent, it does not sit offset');
  assert.equal((css.match(/scroll\(root\)/g) ?? []).length, 1, 'only the progress line is scroll-linked');
  assert.match(css, /header\.header\{[^}]*backdrop-filter:none/, 'the sticky landing header has no blur layer');
});

test('the section intro is short and the honesty note lives on the Run buttons', { skip }, () => {
  assert.ok(!/Every sample is Kotlin|nothing runs in your browser\.</.test(body()));
  assert.ok(body().includes('Real Kotlin on the left, plain Scala 3 calling it on the right. Press Run and see what Kettle can do.'));
  const buttons = html().match(/<button[^>]*class="run-button"[^>]*>/g);
  assert.ok(buttons.length > 0);
  for (const button of buttons) {
    assert.match(button, /title="Shows the output recorded when CI ran this example; nothing runs in your browser"/);
    assert.match(button, /aria-description="Shows the output recorded when CI ran this example; nothing runs in your browser"/);
  }
});

test('the later feature groups sit in a closed More features disclosure and the page ends with a call to action', { skip }, () => {
  const page = html();
  const open = page.indexOf('<details class="vdetail more-features"');
  assert.ok(open > 0 && !/<details class="vdetail more-features"[^>]*\bopen\b/.test(page), 'the disclosure is closed by default');
  const inside = page.slice(open, page.indexOf('</section>', open));
  assert.match(inside, /<summary>More features<\/summary>/);
  assert.ok(!/<summary>[^<]*\d/.test(inside), 'the label has no counter');
  assert.equal((inside.match(/<li class="card/g) ?? []).length, 7);
  assert.ok(inside.includes('data-run'), 'the Run buttons live inside the disclosure');
  assert.ok(open < page.indexOf('Two ways in') && page.indexOf('Two ways in') < page.indexOf('Or from a Scala build'), 'More features, then Two ways in, then the Scala build');
  assert.ok(page.lastIndexOf('class="mini"', open) > 0 && page.lastIndexOf('class="mini"', open) > page.indexOf('id="see-it-run"'), 'the disclosure follows the six pairs');
  const cta = /<section class="cta"[\s\S]*?<\/section>/.exec(page)[0];
  assert.match(cta, /Get started/);
  assert.match(cta, /Gradle usage/);
  assert.match(cta, /sbt usage/);
  assert.ok(page.indexOf('class="cta"') > page.indexOf('Known limits'));
  const script = page.slice(page.indexOf('const openFor'), page.indexOf('const openFor') + 400);
  assert.match(script, /closest\('details'\)/);
  assert.match(script, /holder\.open = true/);
});

test('the feature titles carry no rule above them', { skip }, () => {
  const css = readdirSync(join(DIST, '_astro')).filter((file) => file.endsWith('.css')).map((file) => readFileSync(join(DIST, '_astro', file), 'utf8')).join('');
  assert.ok(!/\.card h3\{[^}]*border/.test(css));
});

test('the matrix names the 3.3 and 3.9 legs as LTS lines and explains the 3.3 one', { skip }, () => {
  const text = /<table class="vmatrix[\s\S]*?<\/table>/.exec(html())[0];
  assert.ok(text.includes('3.3 LTS') && text.includes('3.9 LTS') && !text.includes('TASTy floor'));
  assert.match(text, /title="The oldest Scala 3 line Kettle targets\. This leg checks that scalac 3\.3 accepts the TASTy output\."/);
});

test('Scala samples read like a worksheet: no object, def run or @main wrapper', { skip }, async () => {
  const { featureCards, promotedPairs } = await import('../src/lib/cards.mjs');
  for (const { name, scala } of [...promotedPairs(), ...featureCards()]) {
    assert.ok(!/^\s*(object |def run\b|@main\b)/m.test(scala), `${name} shows a wrapper`);
    assert.ok(!/^\s/.test(scala), `${name} is not dedented to its first statement`);
  }
});

test('the pipeline detail is always visible, not a disclosure', { skip }, () => {
  const page = body();
  assert.ok(!page.includes('<summary>The pipeline in detail'));
  assert.match(page, /<h2 id="pipeline-title"[^>]*>The pipeline in detail<\/h2>/);
});
