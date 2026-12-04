import { useState } from "react";

export default function App() {
  const [count, setCount] = useState(0);
  const [result, setResult] = useState("Call a Kotlin function below");

  async function callPing() {
    setResult(String(await window.saucer.exposed.ping()));
  }

  async function callAdd() {
    setResult(String(await window.saucer.exposed.add(20, 22)));
  }

  return (
    <main>
      <h1>Vite + React + saucer</h1>
      <p>
        The production build of this React app is embedded into the Kotlin
        Multiplatform launcher and served to saucer's webview.
      </p>
      <button type="button" onClick={() => setCount((value) => value + 1)}>
        Clicked {count} {count === 1 ? "time" : "times"}
      </button>

      <h2>Kotlin bridge</h2>
      <p className="result">{result}</p>
      <div className="actions">
        <button type="button" onClick={callPing}>Call ping()</button>
        <button type="button" onClick={callAdd}>Call add(20, 22)</button>
      </div>
    </main>
  );
}
