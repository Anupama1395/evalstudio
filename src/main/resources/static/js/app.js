// EvalStudio page scripts: live run progress, charts, and small UI behaviours.
(function () {
  'use strict';
  const PALETTE = ['#4f46e5', '#0ea5e9', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#ec4899'];

  // ----- Toast: dismiss automatically -----
  const toast = document.getElementById('toast');
  if (toast) setTimeout(() => toast.remove(), 6000);

  // ----- Live progress on a running run -----
  const progress = document.getElementById('progress');
  if (progress && progress.dataset.finished === 'false') {
    const runId = progress.dataset.runId;
    const bar = document.getElementById('progress-bar');
    const text = document.getElementById('progress-text');
    const timer = setInterval(async () => {
      try {
        const res = await fetch('/api/runs/' + runId + '/progress');
        const p = await res.json();
        bar.style.width = p.percent + '%';
        text.textContent = p.completed + ' of ' + p.total + ' answers scored (' + p.percent + '%) · ' + p.duration;
        if (p.finished) {
          clearInterval(timer);
          window.location.reload();
        }
      } catch (e) {
        text.textContent = 'Reconnecting to the server…';
      }
    }, 1500);
  }

  // ----- Charts -----
  if (typeof Chart !== 'undefined') {
    Chart.defaults.font.family = getComputedStyle(document.body).fontFamily;
    Chart.defaults.font.size = 12;
    Chart.defaults.color = '#6b7280';
    Chart.defaults.borderColor = '#eef0f3';
  }

  function shortName(model) {
    return model.replace(/^ollama:/, '');
  }

  function bar(canvasId, labels, datasets, yLabel, max) {
    const el = document.getElementById(canvasId);
    if (!el || typeof Chart === 'undefined') return;
    new Chart(el, {
      type: 'bar',
      data: { labels: labels, datasets: datasets.map(d => Object.assign({ borderRadius: 4, maxBarThickness: 44 }, d)) },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: { display: datasets.length > 1, position: 'bottom', labels: { boxWidth: 10, boxHeight: 10 } },
          tooltip: { backgroundColor: '#111827', padding: 10, cornerRadius: 6 }
        },
        scales: {
          x: { grid: { display: false } },
          y: { beginAtZero: true, max: max, title: { display: !!yLabel, text: yLabel }, ticks: { precision: 0 } }
        }
      }
    });
  }

  const charts = document.getElementById('run-charts');
  if (charts) {
    fetch('/api/runs/' + charts.dataset.runId + '/summary').then(r => r.json()).then(s => {
      const labels = s.models.map(m => shortName(m.model));
      const colors = labels.map((_, i) => PALETTE[i % PALETTE.length]);
      bar('chart-pass', labels, [{ label: 'Pass rate %', data: s.models.map(m => m.passRate.toFixed(1)),
        backgroundColor: colors }], 'Pass rate (%)', 100);
      bar('chart-latency', labels, [{ label: 'Average latency (ms)', data: s.models.map(m => Math.round(m.averageLatencyMs)),
        backgroundColor: colors }], 'Milliseconds');
      bar('chart-category', s.categories, s.models.map((m, i) => ({
        label: shortName(m.model),
        data: s.categories.map(c => (s.categoryPassRate[m.model][c] || 0).toFixed(1)),
        backgroundColor: PALETTE[i % PALETTE.length]
      })), 'Pass rate (%)', 100);
    });
  }

  const board = document.getElementById('chart-leaderboard');
  if (board) {
    fetch('/api/leaderboard').then(r => r.json()).then(rows => {
      if (rows.length === 0) return;
      bar('chart-leaderboard', rows.map(r => shortName(r.model)), [{ label: 'Pass rate %',
        data: rows.map(r => r.passRate.toFixed(1)), backgroundColor: rows.map((_, i) => PALETTE[i % PALETTE.length]) }],
        'Pass rate (%)', 100);
    });
  }
})();
