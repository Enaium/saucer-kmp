const fs = require("fs");
const path = require("path");

const candidates = [
    path.resolve(__dirname, "../../../../examples/compose-wasm/web/webpack/skiko-no-tail-call-loader.cjs"),
    path.resolve(__dirname, "../webpack/skiko-no-tail-call-loader.cjs"),
    path.resolve(__dirname, "../../webpack/skiko-no-tail-call-loader.cjs"),
    path.resolve(process.cwd(), "webpack/skiko-no-tail-call-loader.cjs"),
    path.resolve(process.cwd(), "examples/compose-wasm/web/webpack/skiko-no-tail-call-loader.cjs"),
];
const loader = candidates.find((file) => fs.existsSync(file));
if (!loader) {
    throw new Error("[skiko-no-tail-call] loader not found; checked:\n" + candidates.join("\n"));
}

config.module.rules.push({
    test: /[\\/]skiko\.mjs$/,
    enforce: "pre",
    loader,
});
