import { BlokD1Directory, CurrencyFormat, escapeHtml } from "./directory.js";

const DONUT_PALETTE = [
  "#0F254A", // Deep Navy
  "#16A34A", // Emerald Green
  "#0284C7", // Sky Blue
  "#D97706", // Amber
  "#6366F1", // Indigo
  "#DC2626"  // Danger Red
];

export function computeMonthlyBalanceSeries(yearSummary) {
  let running = Number(yearSummary?.openingBalance || 0);
  return BlokD1Directory.monthNamesShort.map((label, idx) => {
    const m = idx + 1;
    const inc = Number(yearSummary?.monthlyIncome?.[String(m)] || 0);
    const exp = Number(yearSummary?.monthlyExpense?.[String(m)] || 0);
    running += inc - exp;
    return { month: m, label, inc, exp, balance: running };
  });
}

export function renderIncomeExpenseBarChartHtml(monthlyIncome, monthlyExpense, selectedMonth, balanceHidden) {
  const entries = BlokD1Directory.monthNamesShort.map((label, idx) => {
    const m = idx + 1;
    return {
      month: m,
      label,
      inc: Number(monthlyIncome?.[String(m)] || 0),
      exp: Number(monthlyExpense?.[String(m)] || 0)
    };
  });

  const maxVal = Math.max(20000, ...entries.flatMap((e) => [e.inc, e.exp]));
  const active = entries[selectedMonth - 1] || entries[0];

  const barsHtml = entries
    .map((e) => {
      const incH = e.inc > 0 ? Math.max(6, Math.round((e.inc / maxVal) * 124)) : 3;
      const expH = e.exp > 0 ? Math.max(6, Math.round((e.exp / maxVal) * 124)) : 3;
      const isSelected = e.month === selectedMonth;
      return `
        <button
          type="button"
          class="saas-bar-col ${isSelected ? "is-selected" : ""}"
          data-action="select-month"
          data-month="${e.month}"
          title="${e.label}: Pemasukan ${CurrencyFormat.formatRupiah(e.inc)} · Pengeluaran ${CurrencyFormat.formatRupiah(e.exp)}"
        >
          <div class="saas-bar-pair">
            <span class="saas-bar is-income" style="height:${incH}px"></span>
            <span class="saas-bar is-expense" style="height:${expH}px"></span>
          </div>
          <span class="saas-bar-lbl">${e.label}</span>
        </button>
      `;
    })
    .join("");

  return `
    <div class="chart-wrap">
      <div class="chart-meta-bar">
        <div class="chart-meta-focus">
          <span class="muted-sub">Bulan fokus: <strong>${active.label}</strong></span>
          <span class="badge badge-success">+${balanceHidden ? "•••" : CurrencyFormat.formatRupiah(active.inc)}</span>
          <span class="badge badge-danger">-${balanceHidden ? "•••" : CurrencyFormat.formatRupiah(active.exp)}</span>
        </div>
        <div class="chart-legend">
          <span class="legend-item"><i class="legend-dot is-success"></i> Pemasukan</span>
          <span class="legend-item"><i class="legend-dot is-danger"></i> Pengeluaran</span>
        </div>
      </div>
      <div class="saas-bar-grid">
        <div class="saas-y-axis">
          <span>${balanceHidden ? "•••" : CurrencyFormat.formatCompactRupiah(maxVal)}</span>
          <span>${balanceHidden ? "•••" : CurrencyFormat.formatCompactRupiah(Math.round(maxVal / 2))}</span>
          <span>0</span>
        </div>
        <div class="saas-bars-track">${barsHtml}</div>
      </div>
    </div>
  `;
}

export function renderBalanceTrendAreaChartHtml(yearSummary, selectedMonth, balanceHidden) {
  const series = computeMonthlyBalanceSeries(yearSummary);
  const opening = Number(yearSummary?.openingBalance || 0);
  const values = [opening, ...series.map((s) => s.balance)];
  const minV = Math.min(0, ...values);
  const maxV = Math.max(10000, ...values);
  const range = Math.max(1, maxV - minV);

  const w = 520;
  const h = 156;
  const padX = 18;
  const padY = 16;
  const plotW = w - padX * 2;
  const plotH = h - padY * 2;

  const pts = series.map((s, i) => {
    const x = padX + (i / 11) * plotW;
    const y = padY + plotH - ((s.balance - minV) / range) * plotH;
    return { ...s, x, y };
  });

  const linePath = pts
    .map((p, i) => `${i === 0 ? "M" : "L"} ${p.x.toFixed(1)} ${p.y.toFixed(1)}`)
    .join(" ");
  const areaPath = `${linePath} L ${pts[pts.length - 1].x.toFixed(1)} ${(padY + plotH).toFixed(1)} L ${pts[0].x.toFixed(1)} ${(padY + plotH).toFixed(1)} Z`;

  const gridLines = [0, 0.5, 1]
    .map((ratio) => {
      const y = (padY + ratio * plotH).toFixed(1);
      return `<line x1="${padX}" y1="${y}" x2="${w - padX}" y2="${y}" stroke="var(--border)" stroke-dasharray="3 3" stroke-width="1"></line>`;
    })
    .join("");

  const dotsSvg = pts
    .map((p) => {
      const active = p.month === selectedMonth;
      return `
        <g class="trend-node" data-action="select-month" data-month="${p.month}">
          <title>${p.label}: Saldo ${CurrencyFormat.formatRupiah(p.balance)}</title>
          <circle cx="${p.x.toFixed(1)}" cy="${p.y.toFixed(1)}" r="${active ? 5.5 : 3.5}" fill="${active ? "var(--primary)" : "var(--surface)"}" stroke="var(--primary)" stroke-width="2.2" />
        </g>
      `;
    })
    .join("");

  const labelsRow = series
    .map(
      (s) =>
        `<button type="button" class="trend-lbl ${s.month === selectedMonth ? "is-selected" : ""}" data-action="select-month" data-month="${s.month}">${s.label}</button>`
    )
    .join("");

  const activePoint = series[selectedMonth - 1] || series[0];

  return `
    <div class="chart-wrap">
      <div class="chart-meta-bar">
        <div class="chart-meta-focus">
          <span class="muted-sub">Saldo Awal: <strong>${balanceHidden ? "•••" : CurrencyFormat.formatRupiah(opening)}</strong></span>
          <span class="badge badge-navy">${activePoint.label}: ${balanceHidden ? "•••" : CurrencyFormat.formatRupiah(activePoint.balance)}</span>
        </div>
        <div class="muted-sub">Puncak: ${balanceHidden ? "•••" : CurrencyFormat.formatCompactRupiah(maxV)}</div>
      </div>
      <div class="trend-svg-wrap">
        <svg viewBox="0 0 ${w} ${h}" class="trend-svg" preserveAspectRatio="none">
          <defs>
            <linearGradient id="kasBalanceArea" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="var(--primary)" stop-opacity="0.20" />
              <stop offset="100%" stop-color="var(--primary)" stop-opacity="0.01" />
            </linearGradient>
          </defs>
          ${gridLines}
          <path d="${areaPath}" fill="url(#kasBalanceArea)"></path>
          <path d="${linePath}" fill="none" stroke="var(--primary)" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"></path>
          ${dotsSvg}
        </svg>
        <div class="trend-labels-row">${labelsRow}</div>
      </div>
    </div>
  `;
}

export function renderDuesCollectionChartHtml(yearSummary, monthlyFee, selectedMonth, balanceHidden) {
  const entries = BlokD1Directory.monthNamesShort.map((label, idx) => {
    const m = idx + 1;
    const paid = BlokD1Directory.houseIds.filter((id) => {
      const arr = yearSummary?.duesMonths?.[id];
      return Array.isArray(arr) && arr.some((x) => Number(x) === m);
    }).length;
    return { month: m, label, paid, pct: Math.round((paid / 21) * 100) };
  });

  const active = entries[selectedMonth - 1] || entries[0];

  const colsHtml = entries
    .map((e) => {
      const hPx = e.paid > 0 ? Math.max(8, Math.round((e.paid / 21) * 116)) : 4;
      const isSelected = e.month === selectedMonth;
      return `
        <button
          type="button"
          class="saas-bar-col ${isSelected ? "is-selected" : ""}"
          data-action="select-month"
          data-month="${e.month}"
          title="${e.label}: ${e.paid}/21 rumah (${e.pct}%)"
        >
          <div class="dues-bar-val">${e.paid}</div>
          <div class="dues-bar-track">
            <span class="dues-bar-fill ${e.paid === 21 ? "is-full" : ""}" style="height:${hPx}px"></span>
          </div>
          <span class="saas-bar-lbl">${e.label}</span>
        </button>
      `;
    })
    .join("");

  return `
    <div class="chart-wrap">
      <div class="chart-meta-bar">
        <div class="chart-meta-focus">
          <span class="badge badge-success">${active.label}: ${active.paid}/21 Rumah (${active.pct}%)</span>
          <span class="muted-sub">${balanceHidden ? "•••" : CurrencyFormat.formatRupiah(active.paid * monthlyFee)} terkumpul</span>
        </div>
        <span class="muted-sub">Target 21 rumah/bln</span>
      </div>
      <div class="dues-chart-grid">${colsHtml}</div>
    </div>
  `;
}

export function renderDonutChartHtml(yearSummary, donutMode = "EXPENSE", balanceHidden = false) {
  let slices = [];
  if (donutMode === "EXPENSE") {
    const entries = Object.entries(yearSummary?.categoryExpenses || {}).filter(([, v]) => Number(v) > 0);
    slices = entries
      .sort((a, b) => Number(b[1]) - Number(a[1]))
      .map(([name, val], i) => ({
        label: name,
        value: Number(val),
        color: DONUT_PALETTE[i % DONUT_PALETTE.length]
      }));
  } else {
    const opening = Number(yearSummary?.openingBalance || 0);
    const dues = Number(yearSummary?.totalDuesIncome || 0);
    const other = Number(yearSummary?.totalOtherIncome || 0);
    if (dues > 0) slices.push({ label: "Iuran Warga", value: dues, color: "#16A34A" });
    if (other > 0) slices.push({ label: "Pemasukan Lain", value: other, color: "#0284C7" });
    if (opening > 0) slices.push({ label: "Saldo Awal", value: opening, color: "#0F254A" });
  }

  const total = slices.reduce((acc, s) => acc + s.value, 0);
  const r = 52;
  const circumference = 2 * Math.PI * r;
  let offset = 0;

  const circlesSvg =
    total > 0
      ? slices
          .map((s) => {
            const len = (s.value / total) * circumference;
            const seg = `
              <circle
                cx="70" cy="70" r="${r}"
                fill="none"
                stroke="${s.color}"
                stroke-width="18"
                stroke-dasharray="${len.toFixed(2)} ${circumference.toFixed(2)}"
                stroke-dashoffset="${(-offset).toFixed(2)}"
                transform="rotate(-90 70 70)"
              ></circle>
            `;
            offset += len;
            return seg;
          })
          .join("")
      : `<circle cx="70" cy="70" r="${r}" fill="none" stroke="var(--border)" stroke-width="18"></circle>`;

  const legendHtml =
    slices.length > 0
      ? slices
          .map((s) => {
            const pct = total > 0 ? Math.round((s.value / total) * 100) : 0;
            return `
              <div class="donut-legend-row">
                <span class="legend-dot" style="background:${s.color}"></span>
                <span class="donut-legend-label">${escapeHtml(s.label)}</span>
                <span class="donut-legend-val">${balanceHidden ? "•••" : CurrencyFormat.formatCompactRupiah(s.value)} (${pct}%)</span>
              </div>
            `;
          })
          .join("")
      : `<div class="muted-note">Belum ada data ${donutMode === "EXPENSE" ? "pengeluaran" : "sumber dana"} di tahun ini.</div>`;

  return `
    <div class="donut-wrap">
      <div class="donut-svg-box">
        <svg viewBox="0 0 140 140" width="140" height="140">
          ${circlesSvg}
        </svg>
        <div class="donut-center">
          <span class="donut-center-sub">${donutMode === "EXPENSE" ? "Total Keluar" : "Total Dana"}</span>
          <span class="donut-center-val">${balanceHidden ? "•••" : CurrencyFormat.formatCompactRupiah(total)}</span>
        </div>
      </div>
      <div class="donut-legend-list">${legendHtml}</div>
    </div>
  `;
}
