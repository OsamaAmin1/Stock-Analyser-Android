# PC-to-Android acquisition conversion rule — R40
Source reference: recovered R24/acquisition_r4 (locked original remains untouched).
- financial.go: navigate → financialState → financial_probe inspect → stable financialSignature → retain probe and status → optional period/traversal/extras. Port the lifecycle, not only selectors.
- cdp.go: Page.navigate + document.body/readyState !== loading → WebView loadUrl + page callbacks + destination path + document readiness probe.
- CDP Runtime.evaluate → WebView evaluateJavascript, JSON object result, reject stale generation/navigation callbacks; preserve explicit evaluation error status.
- adapters/financial_structure.js: use existing aligned metrics, reporting periods, units, displayed values, per-cell lock exclusion and display precision; do not synthesize numeric values. R40 mobile adaptation retains reasoned structural diagnostics and boxless-row eligibility.
- adapters/financial_probe.js: distinguish navigation, document readiness, structural readiness, numerical observations and stable signatures. R40 ports this separation and bounded public rendered table diagnostics, not the entire original probe.
- PC rendered_layout.js (path/geometry recovery), discover.js, financial_extras.js, traversal.go, dividend_history.go, annual/quarterly period actions remain future explicit ports; don't silently claim parity.
- Never port desktop CDP transport, profile directories, credentials, process code or access restrictions bypass into Android.
- Android session is provider-controlled. Security restrictions retained. Use only with provider permission.
- Validate the selected company/category first; preserve zero-value and failed observations as diagnostics, not admitted facts. Income-statement gate before the other five.
- Keep raw capture distinct from locked financial and trading contracts and qualification.
- Do not modify previously locked source baselines; native build and actual device qualification are distinct gates.
