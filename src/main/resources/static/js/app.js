// EvalStudio page scripts: live run progress and Chart.js charts.
(function () {
  const COLORS = ['#2563eb', '#16a34a', '#f59e0b', '#dc2626', '#7c3aed', '#0891b2', '#db2777'];

  // ----- Live progress on the run page -----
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
        text.textContent = p.status + ': ' + p.completed + ' of ' + p.total + ' answers (' + p.percent + '%), ' + p.duration;
        if (p.finished) {
          clearInterval(timer);
          window.location.reload();
        }
      } catch (e) {
        text.textContent = 'Waiting for the server...';
      }
    }, 1500);
  }

  function shortName(model) {
    return model.replace(/^ollama:/, '');
  }

  function bar(canvasId, labels, datasets, yLabel, max) {
    const el = document.getElementById(canvasId);
    if (!el || typeof Chart === 'undefined') return;
    new Chart(el, {
      type: 'bar',
      data: { labels: labels, datasets: datasets },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: { legend: { display: datasets.length > 1 } },
        scales: { y: { beginAtZero: true, max: max, title: { display: true, text: yLabel } } }
      }
    });
  }

  // ----- Run page charts -----
  const charts = document.getElementById('run-charts');
  if (charts) {
    fetch('/api/runs/' + charts.dataset.runId + '/summary').then(r => r.json()).then(s => {
      const labels = s.models.map(m => shortName(m.model));
      bar('chart-pass', labels, [{ label: 'Pass rate %', data: s.models.map(m => m.passRate.toFixed(1)),
        backgroundColor: COLORS.slice(0, labels.length) }], 'Pass rate (%)', 100);
      bar('chart-latency', labels, [{ label: 'Average latency (ms)', data: s.models.map(m => Math.round(m.averageLatencyMs)),
        backgroundColor: COLORS.slice(0, labels.length) }], 'Milliseconds');
      bar('chart-category', s.categories, s.models.map((m, i) => ({
        label: shortName(m.model),
        data: s.categories.map(c => (s.categoryPassRate[m.model][c] || 0).toFixed(1)),
        backgroundColor: COLORS[i % COLORS.length]
      })), 'Pass rate (%)', 100);
    });
  }

  // ----- Dashboard leaderboard -----
  const board = document.getElementById('chart-leaderboard');
  if (board) {
    fetch('/api/leaderboard').then(r => r.json()).then(rows => {
      if (rows.length === 0) return;
      bar('chart-leaderboard', rows.map(r => shortName(r.model)), [{ label: 'Pass rate %',
        data: rows.map(r => r.passRate.toFixed(1)), backgroundColor: COLORS.slice(0, rows.length) }], 'Pass rate (%)', 100);
    });
  }
})();
