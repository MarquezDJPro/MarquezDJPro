// BAGO: Web Worker para sa OffscreenCanvas rendering kung suportado ng device

var canvases = {};

function renderSpectrum(ctx, width, height, bins, color, mode) {
  ctx.clearRect(0, 0, width, height);
  if (mode === 'off' || !bins || bins.length === 0) return;

  ctx.fillStyle = color;
  ctx.strokeStyle = color;
  ctx.lineWidth = 2;

  if (mode === 'bars') {
    var barCount = 28;
    var step = Math.max(1, Math.floor(bins.length / barCount));
    var barW = width / barCount;
    ctx.beginPath();
    for (var i = 0; i < barCount; i++) {
      var val = bins[Math.min(bins.length - 1, i * step)] / 255;
      var h = Math.max(2, val * (height - 4));
      ctx.rect(i * barW + 1, height - h, Math.max(1, barW - 2), h);
    }
    ctx.fill();
  } else {
    // 'waveform' single-path mode
    ctx.beginPath();
    var sliceW = width / Math.max(1, bins.length - 1);
    for (var j = 0; j < bins.length; j++) {
      var v = (bins[j] - 128) / 128;
      var y = height * 0.5 + v * (height * 0.42);
      if (j === 0) ctx.moveTo(0, y);
      else ctx.lineTo(j * sliceW, y);
    }
    ctx.stroke();
  }
}

self.onmessage = function (ev) {
  var msg = ev.data;
  if (!msg) return;
  if (msg.type === 'register') {
    if (msg.canvas && msg.id) {
      canvases[msg.id] = {
        canvas: msg.canvas,
        ctx: msg.canvas.getContext('2d'),
        color: msg.color || '#00E5FF'
      };
    }
  } else if (msg.type === 'draw') {
    var item = canvases[msg.id];
    if (item && item.ctx) {
      renderSpectrum(item.ctx, item.canvas.width, item.canvas.height, msg.bins, msg.color || item.color, msg.mode || 'waveform');
    }
  } else if (msg.type === 'unregister') {
    delete canvases[msg.id];
  }
};
