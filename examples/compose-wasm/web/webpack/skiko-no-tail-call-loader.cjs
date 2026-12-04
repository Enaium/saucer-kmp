// WebKit (macOS/iOS 27.2) miscompiles tail calls from JS into Wasm when the
// callee takes f32/f64 arguments: 0 and 1 arrive as NaN. skiko.mjs exposes
// every Wasm export through a tail-call wrapper, so Skia drawing breaks and the
// canvas stays blank in WKWebView. A call inside try/catch is not in tail
// position, which keeps the JS frame alive and avoids the JSC bug.
const WRAPPER = /\(\.\.\.a\) => \((\w+) = loadedWasm\._\["\1"\]\)\(\.\.\.a\)/g;

module.exports = function skikoNoTailCallLoader(source) {
    let patched = 0;
    const result = source.replace(WRAPPER, (_, name) => {
        patched++;
        return `(...a) => { try { return (${name} = loadedWasm._["${name}"])(...a) } catch (e) { throw e } }`;
    });
    if (patched === 0) {
        throw new Error("skiko.mjs wrapper format changed; WebKit 329421 workaround not applied");
    }
    console.log(`[skiko-no-tail-call] patched ${patched} Wasm export wrappers`);
    this.cacheable && this.cacheable();
    return result;
};
