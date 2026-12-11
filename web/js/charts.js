import { BlokD1Directory, CurrencyFormat, escapeHtml } from "./directory.js";

const DONUT_PALETTE = [
  "#10B981", // ChartEmerald
  "#F5A623", // ChartGold
  "#3B82F6", // ChartSky
  "#8B5CF6", // ChartIndigo
  "#06B6D4", // ChartTeal
  "#EF4444"  // ChartCoral
];

export function renderHeroProgressRingSvg(paidCount) {
  const ratio = Math.max(0, Math.min(1, paidCount / 21));
  const r = 30;
  const c = 2 * Math.PI * r;
  const dash = paidCount > 0 ? Math.max(8, ratio * c) : 0;

  return `
    <div class="hero-ring" aria-label="${paidCount} dari 21 rumah lunas">
      <svg viewBox="0 0 76 76" width="76" height="76">
        <circle cx="38" cy="38" r="${r}" fill="none" stroke="rgba(255,255,255,0.14)" stroke-width="6.5"></circle>
        <circle
          cx="38" cy="38" r="${r}"
          fill="none"
          stroke="#FBBF24"
          stroke-width="6.5"
          stroke-linecap="round"
          stroke-dasharray="${dash.toFixed(1)} ${c.toFixed(1)}"
          transform="rotate(-90 38 38)"
        ></circle>
      </svg>
      <div class="hero-ring-center">
        <span class="hero-ring-num">${paidCount}/21</span>
        <span class="hero-ring-sub">Lunas</span>
      </div>
    </div>
  `;
}

export function renderMonthlyBarChartHtml(monthlyIncome, monthlyExpense, selectedMonth, balanceHidden) {
  const entries = BlokD1Directory.monthNamesShort.map((label, idx) => {
    const m = idx + 1;
    const inc = Number(monthlyIncome?.[String(m)] || 0);
    const exp = Number(monthlyExpense?.[String(m)] || 0);
    return { month: m, label, inc, exp };
  });

  const maxVal = Math.max(10000, ...entries.flatMap((e) => [e.inc, e.exp]));
  const active = entries[selectedMonth - 1] || entries[0];

  const barsHtml = entries
    .map((e) => {
      const incH = Math.max(e.inc > 0 ? 6 : 2, Math.round((e.inc / maxVal) * 96));
      const expH = Math.max(e.exp > 0 ? 6 : 2, Math.round((e.exp / maxVal) * 96));
      const isSelected = e.month === selectedMonth;
      return `
        <button
          type="button"
          class="bar-col ${isSelected ? "is-selected" : ""}"
          data-action="select-month"
          data-month="${e.month}"
          title="${e.label}: Masuk ${CurrencyFormat.formatRupiah(e.inc)}, Keluar ${CurrencyFormat.formatRupiah(e.exp)}"
        >
          <div class="bar-pair">
            <span class="bar-fill is-income" style="height:${incH}px"></span>
            <span class="bar-fill is-expense" style="height:${expH}px"></span>
          </div>
          <span class="bar-label">${e.label}</span>
        </button>
      `;
    })
    .join("");

  return `
    <div class="chart-box">
      <div class="chart-head">
        <div>
          <div class="chart-title">Arus Kas Bulanan</div>
          <div class="chart-sub">
            ${active.label}:
            <strong class="text-emerald">+${balanceHidden ? "•••" : CurrencyFormat.formatCompactRupiah(active.inc)}</strong>
            ·
            <strong class="text-coral">-${balanceHidden ? "•••" : CurrencyFormat.formatCompactRupiah(active.exp)}</strong>
          </div>
        </div>
        <div class="chart-legend-inline">
          <span class="legend-dot is-emerald"></span><span>Masuk</span>
          <span class="legend-dot is-coral"></span><span>Keluar</span>
        </div>
      </div>
      <div class="bar-chart-grid">${barsHtml}</div>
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
    if (dues > 0) slices.push({ label: "Iuran Warga", value: dues, color: "#10B981" });
    if (other > 0) slices.push({ label: "Pemasukan Lain", value: other, color: "#3B82F6" });
    if (opening > 0) slices.push({ label: "Saldo Awal", value: opening, color: "#F5A623" });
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
                stroke-width="20"
                stroke-dasharray="${len.toFixed(2)} ${circumference.toFixed(2)}"
                stroke-dashoffset="${(-offset).toFixed(2)}"
                transform="rotate(-90 70 70)"
              ></circle>
            `;
            offset += len;
            return seg;
          })
          .join("")
      : `<circle cx="70" cy="70" r="${r}" fill="none" stroke="var(--outline-variant)" stroke-width="20"></circle>`;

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
    <div class="chart-box">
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
    </div>
  `;
}
