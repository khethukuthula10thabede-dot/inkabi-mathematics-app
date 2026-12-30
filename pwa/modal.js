// Safe, accessible in-app modal form helper (zero innerHTML, mobile-first)

function makeEl(tag, attrs = {}, children = []) {
  const node = document.createElement(tag);
  for (const [key, val] of Object.entries(attrs)) {
    if (key === "className") node.className = val;
    else if (key === "text") node.textContent = val;
    else if (key === "style") node.setAttribute("style", val);
    else if (key === "checked") node.checked = Boolean(val);
    else if (key === "selected") node.selected = Boolean(val);
    else if (key.startsWith("on") && typeof val === "function") {
      node.addEventListener(key.slice(2).toLowerCase(), val);
    } else if (val !== false && val !== null && val !== undefined) {
      node.setAttribute(key, String(val));
    }
  }
  const list = Array.isArray(children) ? children : [children];
  for (const child of list) {
    if (child === null || child === undefined || child === false) continue;
    node.appendChild(typeof child === "string" ? document.createTextNode(child) : child);
  }
  return node;
}

/**
 * Opens an accessible modal dialog with form fields and returns Promise<object|null>.
 * Each field: { name, label, type, value, placeholder, required, options, min, max, hint }
 */
export function openFormModal({ title, subtitle = "", fields = [], submitLabel = "Save", danger = false, onValidate = null }) {
  return new Promise((resolve) => {
    const backdrop = makeEl("div", { className: "modal-backdrop", role: "dialog", "aria-modal": "true" });
    const inputs = {};
    const errorBox = makeEl("div", { className: "alert alert-danger hidden" });

    const close = (result) => {
      document.removeEventListener("keydown", onKey);
      backdrop.remove();
      resolve(result);
    };

    const onKey = (e) => {
      if (e.key === "Escape") close(null);
    };
    document.addEventListener("keydown", onKey);

    const form = makeEl("form", {
      className: "modal-card",
      onsubmit: (e) => {
        e.preventDefault();
        errorBox.classList.add("hidden");
        const values = {};
        for (const f of fields) {
          const inp = inputs[f.name];
          if (!inp) continue;
          if (f.type === "checkbox") {
            values[f.name] = Boolean(inp.checked);
          } else if (f.type === "number") {
            const num = Number(inp.value);
            values[f.name] = Number.isFinite(num) ? Math.round(num) : 0;
          } else {
            values[f.name] = String(inp.value || "").trim();
          }
          if (f.required && (f.type !== "checkbox" && !values[f.name])) {
            errorBox.textContent = `${f.label} is required.`;
            errorBox.classList.remove("hidden");
            inp.focus();
            return;
          }
          if (f.type === "url" && values[f.name] && !values[f.name].startsWith("https://")) {
            errorBox.textContent = `${f.label} must start with https://`;
            errorBox.classList.remove("hidden");
            inp.focus();
            return;
          }
        }
        if (onValidate) {
          const err = onValidate(values);
          if (err) {
            errorBox.textContent = err;
            errorBox.classList.remove("hidden");
            return;
          }
        }
        close(values);
      }
    });

    form.appendChild(makeEl("div", { className: "row space-between", style: "margin-bottom:8px;" }, [
      makeEl("h3", { text: title, style: "margin:0;color:#061326;font-size:17px;" }),
      makeEl("button", {
        type: "button",
        className: "btn btn-outline",
        style: "min-height:36px;padding:4px 10px;",
        text: "✕",
        "aria-label": "Close dialog",
        onclick: () => close(null)
      })
    ]));

    if (subtitle) {
      form.appendChild(makeEl("p", { className: "muted", text: subtitle, style: "margin:0 0 12px;" }));
    }

    for (const f of fields) {
      if (f.type === "checkbox") {
        const cb = makeEl("input", { type: "checkbox", checked: Boolean(f.value), id: `mf-${f.name}`, style: "width:20px;height:20px;accent-color:#0B2244;" });
        inputs[f.name] = cb;
        form.appendChild(makeEl("label", { className: "check-row", for: `mf-${f.name}` }, [
          cb,
          makeEl("span", {}, [
            makeEl("div", { text: f.label, style: "font-weight:700;font-size:13px;color:#061326;" }),
            f.hint ? makeEl("div", { text: f.hint, className: "muted", style: "font-size:11px;" }) : null
          ])
        ]));
        continue;
      }

      let control;
      if (f.type === "textarea") {
        control = makeEl("textarea", {
          id: `mf-${f.name}`,
          rows: f.rows || 3,
          placeholder: f.placeholder || ""
        });
        control.value = f.value ?? "";
      } else if (f.type === "select") {
        control = makeEl("select", { id: `mf-${f.name}` });
        for (const opt of f.options || []) {
          const optEl = makeEl("option", { value: opt.value, text: opt.label, selected: String(opt.value) === String(f.value ?? "") });
          control.appendChild(optEl);
        }
      } else {
        control = makeEl("input", {
          id: `mf-${f.name}`,
          type: f.type || "text",
          value: f.value ?? "",
          placeholder: f.placeholder || "",
          min: f.min,
          max: f.max
        });
      }
      inputs[f.name] = control;
      form.appendChild(makeEl("div", { className: "field" }, [
        makeEl("label", { text: f.label, for: `mf-${f.name}` }),
        control,
        f.hint ? makeEl("div", { className: "muted", text: f.hint, style: "font-size:11px;margin-top:3px;" }) : null
      ]));
    }

    form.appendChild(errorBox);
    form.appendChild(makeEl("div", { className: "row", style: "margin-top:12px;justify-content:flex-end;" }, [
      makeEl("button", { type: "button", className: "btn btn-outline", text: "Cancel", onclick: () => close(null) }),
      makeEl("button", { type: "submit", className: danger ? "btn btn-danger" : "btn btn-primary", text: submitLabel })
    ]));

    backdrop.addEventListener("click", (e) => {
      if (e.target === backdrop) close(null);
    });
    backdrop.appendChild(form);
    document.body.appendChild(backdrop);

    const first = fields[0] && inputs[fields[0].name];
    if (first && first.focus) setTimeout(() => first.focus(), 30);
  });
}

export function openConfirmModal({ title, message, confirmLabel = "Confirm", danger = false }) {
  return openFormModal({ title, subtitle: message, fields: [], submitLabel: confirmLabel, danger }).then((r) => r !== null);
}
