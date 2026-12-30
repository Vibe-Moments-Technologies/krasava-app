package com.jetbrains.kmpapp.screens.map

object MapHtmlGenerator {

    fun generateHtml(
        svgContent: String,
        palette: MapThemePalette,
        campusId: String = "",
        showStairs: Boolean = true,
        showLabels: Boolean = true,
        showCoordinatePlane: Boolean = false,
        focusedLabels: List<Int> = emptyList()
    ): String {
        // 1. Parse viewBox from SVG content to extract base coordinate space
        val vbRegex = Regex("""viewBox=["']\s*([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s*["']""")
        val vbMatch = vbRegex.find(svgContent)
        val origX = vbMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val origY = vbMatch?.groupValues?.get(2)?.toDoubleOrNull() ?: 0.0
        val origW = vbMatch?.groupValues?.get(3)?.toDoubleOrNull() ?: 4000.0
        val origH = vbMatch?.groupValues?.get(4)?.toDoubleOrNull() ?: 4000.0

        // 2. Prepare SVG root tag: inject id="map-svg", width/height 100%, preserveAspectRatio
        val svgTagRegex = Regex("""<svg\b([^>]*)>""")
        val firstSvgMatch = svgTagRegex.find(svgContent)
        val preparedSvg = if (firstSvgMatch != null) {
            var tag = firstSvgMatch.value
            tag = tag.replace(Regex("""\bwidth=["'][^"']*["']"""), "")
            tag = tag.replace(Regex("""\bheight=["'][^"']*["']"""), "")
            tag = tag.replace(Regex("""\bid=["'][^"']*["']"""), "")
            tag = tag.replace(Regex("""\bpreserveAspectRatio=["'][^"']*["']"""), "")
            tag = tag.replace(Regex("""style=["'][^"']*["']"""), "")
            val newTag = tag.replace(">", """ id="map-svg" width="100%" height="100%" preserveAspectRatio="xMidYMid meet" style="display:block;width:100%;height:100%;touch-action:none;overflow:visible;">""")
            svgContent.substring(0, firstSvgMatch.range.first) + newTag + svgContent.substring(firstSvgMatch.range.last + 1)
        } else {
            svgContent
        }

        val themeStyles = """
            /* Map colors follow the active app theme */
            .map-wall-area {
              fill: ${palette.background} !important;
              stroke: ${palette.wallColor} !important;
              stroke-width: 5px !important;
            }
            .map-corridor-zone {
              fill: ${palette.background} !important;
              stroke: ${palette.wallColor} !important;
              stroke-width: 5px !important;
              cursor: pointer;
            }
            g[role="button"] path,
            g[role="button"] rect {
              fill: ${palette.roomFill} !important;
              stroke: ${palette.wallColor} !important;
              stroke-width: 5px !important;
              cursor: pointer;
            }
            .map-wall {
              fill: none !important;
              stroke: ${palette.wallColor} !important;
              stroke-width: 5px !important;
            }
            .map-door {
              fill: none !important;
              stroke: #000000 !important;
              stroke-width: 10px !important;
            }
            g[style*="pointer-events: none"] > path {
              fill: ${palette.background} !important;
              stroke: ${palette.wallColor} !important;
              stroke-width: 5px !important;
            }
            .room-label {
              fill: ${palette.labelFill} !important;
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif !important;
              font-weight: 700 !important;
              letter-spacing: 0.25px;
              stroke: ${palette.labelHalo} !important;
              stroke-width: 3px !important;
              paint-order: stroke fill !important;
              pointer-events: none;
            }
            #markers text {
              fill: ${palette.markerText} !important;
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif !important;
              stroke: ${palette.labelHalo} !important;
              stroke-width: 3.5px !important;
              paint-order: stroke fill !important;
              font-weight: 700 !important;
              pointer-events: none;
            }
            #markers rect {
              fill: ${palette.markerBg} !important;
              stroke: ${palette.markerStroke} !important;
              vector-effect: non-scaling-stroke !important;
            }
            #markers path {
              stroke: ${palette.markerStroke} !important;
              vector-effect: non-scaling-stroke !important;
            }
            g[role="button"].selected-room > path,
            g[role="button"].selected-room > rect,
            .Room.selected-room > path,
            .Room.selected-room > rect {
              fill: ${palette.selectedFill} !important;
              stroke: ${palette.selectedStroke} !important;
              stroke-width: 7px !important;
            }

            /* Legacy MP-1 theme */
            .BigAreaPath { fill: ${palette.outdoorFill} !important; stroke: ${palette.outdoorStroke} !important; vector-effect: non-scaling-stroke !important; }
            rect[fill="#F8F8F8"] { fill: ${palette.outdoorFill} !important; stroke: ${palette.outdoorStroke} !important; vector-effect: non-scaling-stroke !important; }
            rect[fill="#fff"], rect[fill="#FFFFFF"] { fill: ${palette.roomFill} !important; stroke: ${palette.roomStroke} !important; vector-effect: non-scaling-stroke !important; }
            path[fill="#262A34"] { fill: ${palette.labelFill} !important; }
            path[fill="#000"], path[fill="#000000"] { fill: ${palette.onSurface} !important; }
            .Room:hover rect, .Room:active rect { fill: ${palette.selectedFill} !important; }
            """

        val cardBg = cssRgba(palette.surface, 0.92)
        val cardBorder = cssRgba(palette.outlineVariant, 0.6)
        val cardTitleColor = palette.onSurface
        val cardSubColor = palette.onSurfaceVariant

        // Coordinate plane (debug grid) themed colors
        val gridLineStroke = cssRgba(palette.primary, 0.35)
        val gridAxisStroke = cssRgba(palette.primary, 0.95)
        val gridLabelFill = palette.primary
        val gridLabelYFill = palette.secondary

        return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover">
<style>
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%; min-height: 100%;
    position: fixed; top: 0; left: 0; right: 0; bottom: 0;
    overflow: hidden;
    background-color: ${palette.background}; user-select: none; -webkit-user-select: none;
    touch-action: none;
  }
  #viewport {
    width: 100%; height: 100%;
    position: absolute; top: 0; left: 0; right: 0; bottom: 0;
    overflow: hidden;
    cursor: grab;
    touch-action: none;
  }
  #viewport:active { cursor: grabbing; }
  #map-svg {
    display: block !important;
    width: 100% !important;
    height: 100% !important;
    min-width: 100% !important;
    min-height: 100% !important;
    max-width: none !important;
    overflow: visible !important;
    touch-action: none;
  }
  $themeStyles
  .lesson-marker {
    stroke: var(--accent, ${palette.primary});
    fill: var(--badge, ${palette.markerBg});
    stroke-width: 2.5;
    vector-effect: non-scaling-stroke;
    pointer-events: none;
  }
  #map-svg .lesson-label {
    fill: var(--ink, ${palette.markerText}) !important;
    stroke: none !important;
  }
  
            .Room rect, .Room path {
              cursor: pointer;
            }

            /* Floating Info Card */
            .room-card {
              position: absolute;
              top: 140px;
              left: 50%;
              transform: translateX(-50%) translateY(0);
              background: $cardBg;
    border: 1px solid $cardBorder;
    box-shadow: 0 8px 30px rgba(0, 0, 0, 0.22);
    border-radius: 18px;
    padding: 10px 16px;
    z-index: 1000;
    transition: opacity 0.22s cubic-bezier(0.2, 0, 0, 1), transform 0.22s cubic-bezier(0.2, 0, 0, 1);
    pointer-events: auto;
    max-width: 88%;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
  }
  .room-card.hidden {
    opacity: 0;
    transform: translateX(-50%) translateY(-14px);
    pointer-events: none;
  }
  .room-card-content {
    display: flex;
    align-items: center;
    gap: 12px;
  }
  .room-card-icon {
    font-size: 20px;
    line-height: 1;
    flex-shrink: 0;
    display: flex;
    align-items: center;
  }
  .room-card-text {
    display: flex;
    flex-direction: column;
    overflow: hidden;
  }
  .room-card-title {
    font-size: 15px;
    font-weight: 700;
    color: $cardTitleColor;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .room-card-subtitle {
    font-size: 12px;
    color: $cardSubColor;
    margin-top: 1px;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .room-card-close {
    background: transparent;
    border: none;
    color: $cardSubColor;
    font-size: 15px;
    font-weight: bold;
    cursor: pointer;
    padding: 4px 6px;
    margin-left: 6px;
    border-radius: 8px;
    line-height: 1;
    flex-shrink: 0;
  }

            /* Coordinate Plane HUD */
            .coord-hud {
              position: absolute;
              bottom: 92px;
              right: 14px;
              z-index: 900;
              background: $cardBg;
    border: 1px solid $cardBorder;
    box-shadow: 0 8px 30px rgba(0, 0, 0, 0.22);
    border-radius: 12px;
    padding: 10px 12px;
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, "Roboto Mono", monospace;
    font-size: 12px;
    line-height: 1.55;
    color: $cardTitleColor;
    pointer-events: none;
    user-select: none;
    -webkit-user-select: none;
    min-width: 168px;
    transition: opacity 0.2s ease;
  }
  .coord-hud.hidden { opacity: 0; pointer-events: none; }
  .coord-hud .hud-x { color: $gridLabelFill; font-weight: 700; }
  .coord-hud .hud-y { color: $gridLabelYFill; font-weight: 700; }
  .coord-hud .hud-sub { color: $cardSubColor; font-size: 11px; margin-top: 2px; }

  /* Coordinate Plane Grid */
  #coord-plane line { vector-effect: non-scaling-stroke; }
  #coord-plane text {
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    font-weight: 700;
    pointer-events: none;
  }
  #coord-crosshairs line {
    vector-effect: non-scaling-stroke;
    pointer-events: none;
  }
</style>
</head>
<body>
<div id="viewport">
  <div id="room-card" class="room-card hidden">
    <div class="room-card-content">
      <div class="room-card-icon" id="room-card-icon">📍</div>
      <div class="room-card-text">
        <div class="room-card-title" id="room-card-title"></div>
        <div class="room-card-subtitle" id="room-card-subtitle"></div>
      </div>
      <button class="room-card-close" id="room-card-close">✕</button>
    </div>
  </div>
  $preparedSvg
  <div id="coord-hud" class="coord-hud hidden">
    <div><span class="hud-x">X</span> <span id="coord-x">--</span> &nbsp;&nbsp; <span class="hud-y">Y</span> <span id="coord-y">--</span></div>
    <div class="hud-sub" id="coord-extra">step --</div>
  </div>
</div>
<script>
  const viewport = document.getElementById('viewport');
  const svg = document.getElementById('map-svg') || document.querySelector('svg');
  const roomCard = document.getElementById('room-card');
  const roomTitle = document.getElementById('room-card-title');
  const roomSubtitle = document.getElementById('room-card-subtitle');
  const roomIcon = document.getElementById('room-card-icon');
  const roomClose = document.getElementById('room-card-close');

  const campusId = "$campusId";

  const origX = $origX;
  const origY = $origY;
  const origW = $origW;
  const origH = $origH;
  const campusAspect = (origH > 0) ? (origW / origH) : 1.0;

  let curVx = origX;
  let curVy = origY;
  let curVw = origW;
  let curVh = origH;

  let initialVx = origX;
  let initialVy = origY;
  let initialVw = origW;
  let initialVh = origH;

  let minVw = 200;
  let maxVw = origW * 2.0;

  let coordPlaneEnabled = $showCoordinatePlane;
  const GRID_TARGET_PX = 110;
  const GRID_LABEL_PX = 12;

  let ptrActive = false;
  let ptrSxVal = 0;
  let ptrSyVal = 0;

  function applyViewBox() {
    if (!svg) return;
    svg.setAttribute('viewBox', curVx.toFixed(2) + ' ' + curVy.toFixed(2) + ' ' + curVw.toFixed(2) + ' ' + curVh.toFixed(2));
    if (coordPlaneEnabled) { renderGrid(); renderHud(); }
  }

  function calcInitialView() {
    const vW = viewport.clientWidth || window.innerWidth;
    const vH = viewport.clientHeight || window.innerHeight;
    if (!vW || !vH) return;
    const screenAspect = vW / vH;

    let targetVw, targetVh;
    if (screenAspect < 1.0) {
      // Portrait mobile orientation
      if (campusAspect > 1.8) {
        // Very wide campus (e.g. V-78): building fills ~68% of screen height
        targetVh = origH * 1.48;
        targetVw = targetVh * screenAspect;
      } else if (campusAspect >= 1.2) {
        // Moderately wide campus (e.g. V-86): building fills ~80% of screen height
        targetVh = origH * 1.25;
        targetVw = targetVh * screenAspect;
      } else {
        // Compact or tall campus (e.g. S-20, MP-1): fit campus with 10% padding
        const scaleX = origW / (vW * 0.90);
        const scaleY = origH / (vH * 0.90);
        const scale = Math.max(scaleX, scaleY);
        targetVw = vW * scale;
        targetVh = vH * scale;
      }
    } else {
      // Landscape or tablet orientation: fit campus with 10% padding
      const scaleX = origW / (vW * 0.92);
      const scaleY = origH / (vH * 0.92);
      const scale = Math.max(scaleX, scaleY);
      targetVw = vW * scale;
      targetVh = vH * scale;
    }

    const cx = origX + origW / 2;
    const cy = origY + origH / 2;
    initialVw = targetVw;
    initialVh = targetVh;
    initialVx = cx - targetVw / 2;
    initialVy = cy - targetVh / 2;

    minVw = Math.max(150, Math.min(400, origW * 0.05));
    maxVw = Math.max(origW * 1.6, origH * screenAspect * 1.6);
  }

  let animRafId = null;
  window.cancelMapAnimation = function() {
    if (animRafId !== null) cancelAnimationFrame(animRafId);
    animRafId = null;
  };
  function animateTo(targetVx, targetVy, targetVw, targetVh, duration) {
    window.cancelMapAnimation();
    const startVx = curVx, startVy = curVy, startVw = curVw, startVh = curVh;
    const startTime = performance.now();
    const dur = window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : duration;

    function step(time) {
      const elapsed = time - startTime;
      const p = dur ? Math.max(0, Math.min(1, elapsed / dur)) : 1;
      // easeOutCubic curve
      const ease = 1 - Math.pow(1 - p, 3);
      curVx = startVx + (targetVx - startVx) * ease;
      curVy = startVy + (targetVy - startVy) * ease;
      curVw = startVw + (targetVw - startVw) * ease;
      curVh = startVh + (targetVh - startVh) * ease;
      applyViewBox();
      if (p < 1) {
        animRafId = requestAnimationFrame(step);
      } else {
        animRafId = null;
      }
    }
    animRafId = requestAnimationFrame(step);
  }

  function fitToScreen(smooth) {
    calcInitialView();
    if (smooth) {
      animateTo(initialVx, initialVy, initialVw, initialVh, 260);
    } else {
      curVx = initialVx;
      curVy = initialVy;
      curVw = initialVw;
      curVh = initialVh;
      applyViewBox();
    }
  }

  function zoomAt(clientX, clientY, factor, smooth) {
    const vW = viewport.clientWidth || window.innerWidth;
    const vH = viewport.clientHeight || window.innerHeight;
    if (!vW || !vH) return;

    const targetVw = Math.max(minVw, Math.min(maxVw, curVw / factor));
    const targetVh = targetVw * (vH / vW);
    const fracX = clientX / vW;
    const fracY = clientY / vH;

    const targetVx = curVx + fracX * (curVw - targetVw);
    const targetVy = curVy + fracY * (curVh - targetVh);

    if (smooth) {
      animateTo(targetVx, targetVy, targetVw, targetVh, 220);
    } else {
      curVx = targetVx;
      curVy = targetVy;
      curVw = targetVw;
      curVh = targetVh;
      applyViewBox();
    }
  }

  window.zoomIn = function() {
    const vW = viewport.clientWidth || window.innerWidth;
    const vH = viewport.clientHeight || window.innerHeight;
    zoomAt(vW / 2, vH / 2, 1.4, true);
  };
  window.zoomOut = function() {
    const vW = viewport.clientWidth || window.innerWidth;
    const vH = viewport.clientHeight || window.innerHeight;
    zoomAt(vW / 2, vH / 2, 1 / 1.4, true);
  };
  window.resetView = function() {
    fitToScreen(true);
  };
  const labels = svg.querySelectorAll('.room-label');
  const focus = [${focusedLabels.joinToString(",")}].map(i => labels[i]).filter(Boolean);
  for (const label of labels) {
    // Scale in the existing DOM instead of rebuilding the whole SVG in Kotlin.
    const size = Number(label.getAttribute('font-size'));
    if (size > 0) label.setAttribute('font-size', size * 1.3);
    if (label.textContent.trim() === '🪜') label.classList.add('stair-label');
  }
  for (const label of focus) label.classList.add('lesson-label');
  window.setLayerVisibility = function(section, show) {
    // S-20 draws its stairs as text, the other plans use a marker group.
    const selector = section === 'stairs' ? '#markers, .stair-label'
      : '.room-label:not(.stair-label):not(.lesson-label)';
    for (const el of svg.querySelectorAll(selector)) el.style.display = show ? '' : 'none';
  };
  if (!$showStairs) window.setLayerVisibility('stairs', false);
  if (!$showLabels) window.setLayerVisibility('labels', false);

            window.setCoordinatePlane = function(show) {
              coordPlaneEnabled = !!show;
              const g = document.getElementById('coord-plane');
              if (g) { g.style.display = coordPlaneEnabled ? '' : 'none'; }
              const hud = document.getElementById('coord-hud');
              if (hud) { hud.classList.toggle('hidden', !coordPlaneEnabled); }
              if (!coordPlaneEnabled) ptrActive = false;
              if (coordPlaneEnabled) { renderGrid(); renderHud(); }
            };

            function hexToRgba(hex, alpha) {
              const h = (hex || '').replace('#', '');
              if (h.length < 6) return hex;
              const r = parseInt(h.substring(0, 2), 16);
              const g = parseInt(h.substring(2, 4), 16);
              const b = parseInt(h.substring(4, 6), 16);
              return 'rgba(' + r + ', ' + g + ', ' + b + ', ' + alpha + ')';
            }

            window.setThemePalette = function(p) {
              if (!p) return;
              svg.style.setProperty('--accent', p.primary);
              svg.style.setProperty('--badge', p.markerBg);
              svg.style.setProperty('--ink', p.markerText);
              let style = document.getElementById('theme-style');
              if (!style) {
                style = document.createElement('style');
                style.id = 'theme-style';
                document.head.appendChild(style);
              }
              style.textContent =
                '.map-wall-area { fill: ' + p.background + ' !important; stroke: ' + p.wallColor + ' !important; stroke-width: 5px !important; }' +
                '.map-corridor-zone { fill: ' + p.background + ' !important; stroke: ' + p.wallColor + ' !important; stroke-width: 5px !important; cursor: pointer; }' +
                'g[role="button"] path, g[role="button"] rect { fill: ' + p.roomFill + ' !important; stroke: ' + p.wallColor + ' !important; stroke-width: 5px !important; cursor: pointer; }' +
                '.map-wall { fill: none !important; stroke: ' + p.wallColor + ' !important; stroke-width: 5px !important; }' +
                '.map-door { fill: none !important; stroke: #000000 !important; stroke-width: 10px !important; }' +
                'g[style*="pointer-events: none"] > path { fill: ' + p.background + ' !important; stroke: ' + p.wallColor + ' !important; stroke-width: 5px !important; }' +
                '.room-label { fill: ' + p.labelFill + ' !important; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif !important; font-weight: 700 !important; letter-spacing: 0.25px; stroke: ' + p.labelHalo + ' !important; stroke-width: 3px !important; paint-order: stroke fill !important; pointer-events: none; }' +
                '#markers text { fill: ' + p.markerText + ' !important; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif !important; stroke: ' + p.labelHalo + ' !important; stroke-width: 3.5px !important; paint-order: stroke fill !important; font-weight: 700 !important; pointer-events: none; }' +
                '#markers rect { fill: ' + p.markerBg + ' !important; stroke: ' + p.markerStroke + ' !important; vector-effect: non-scaling-stroke !important; }' +
                '#markers path { stroke: ' + p.markerStroke + ' !important; vector-effect: non-scaling-stroke !important; }' +
                'g[role="button"].selected-room > path, g[role="button"].selected-room > rect, .Room.selected-room > path, .Room.selected-room > rect { fill: ' + p.selectedFill + ' !important; stroke: ' + p.selectedStroke + ' !important; stroke-width: 7px !important; }' +
                '.BigAreaPath { fill: ' + p.outdoorFill + ' !important; stroke: ' + p.outdoorStroke + ' !important; vector-effect: non-scaling-stroke !important; }' +
                'rect[fill="#F8F8F8"] { fill: ' + p.outdoorFill + ' !important; stroke: ' + p.outdoorStroke + ' !important; vector-effect: non-scaling-stroke !important; }' +
                'rect[fill="#fff"], rect[fill="#FFFFFF"] { fill: ' + p.roomFill + ' !important; stroke: ' + p.roomStroke + ' !important; vector-effect: non-scaling-stroke !important; }' +
                'path[fill="#262A34"] { fill: ' + p.labelFill + ' !important; }' +
                'path[fill="#000"], path[fill="#000000"] { fill: ' + p.onSurface + ' !important; }' +
                '.Room:hover rect, .Room:active rect { fill: ' + p.selectedFill + ' !important; }';
              document.documentElement.style.backgroundColor = p.background || '';
              document.body.style.backgroundColor = p.background || '';
              const cardBg = hexToRgba(p.surface, 0.92);
              const cardBorder = hexToRgba(p.outlineVariant, 0.6);
              document.querySelectorAll('.room-card, .coord-hud').forEach(el => {
                el.style.background = cardBg;
                el.style.borderColor = cardBorder;
              });
              document.querySelectorAll('.room-card-title').forEach(el => { el.style.color = p.onSurface; });
              document.querySelectorAll('.room-card-subtitle, .room-card-close').forEach(el => { el.style.color = p.onSurfaceVariant; });
              document.querySelectorAll('.coord-hud').forEach(el => { el.style.color = p.onSurface; });
              document.querySelectorAll('.coord-hud .hud-sub').forEach(el => { el.style.color = p.onSurfaceVariant; });
            };

  function coordStep(raw) {
    if (!(raw > 0)) return 1;
    const exp = Math.floor(Math.log(raw) / Math.LN10);
    const base = Math.pow(10, exp);
    const f = raw / base;
    let nf;
    if (f <= 1) nf = 1;
    else if (f <= 2) nf = 2;
    else if (f <= 5) nf = 5;
    else nf = 10;
    return nf * base;
  }

  function fmtCoord(v) {
    return Number(v.toFixed(2)).toString();
  }

  function gridStep() {
    const m = svg.getScreenCTM();
    const scale = m && Math.hypot(m.a, m.b);
    return coordStep(GRID_TARGET_PX / (scale || 1));
  }

  function svgElNS(tag, attrs) {
    const el = document.createElementNS('http://www.w3.org/2000/svg', tag);
    for (const key in attrs) {
      if (Object.prototype.hasOwnProperty.call(attrs, key)) { el.setAttribute(key, attrs[key]); }
    }
    return el;
  }

  function renderGrid() {
    if (!svg || !viewport) return;
    let g = document.getElementById('coord-plane');
    if (!g) {
      g = svgElNS('g', { 'id': 'coord-plane', 'pointer-events': 'none' });
      svg.appendChild(g);
    }
    g.innerHTML = '';
    if (!coordPlaneEnabled) { g.style.display = 'none'; return; }
    g.style.display = '';

    const vW = viewport.clientWidth || window.innerWidth;
    const vH = viewport.clientHeight || window.innerHeight;
    if (!vW || !vH) return;

    const step = gridStep();
    const fontSvg = GRID_LABEL_PX * curVw / vW;
    const labelPad = fontSvg * 0.45;

    const x0 = Math.floor(curVx / step) * step;
    const x1 = Math.ceil((curVx + curVw) / step) * step;
    for (let x = x0; x <= x1; x = +(x + step).toFixed(6)) {
      const isAxis = (x === 0);
      g.appendChild(svgElNS('line', {
        'x1': x, 'y1': curVy, 'x2': x, 'y2': curVy + curVh,
        'stroke': isAxis ? '$gridAxisStroke' : '$gridLineStroke',
        'stroke-width': isAxis ? 1.4 : 1,
        'vector-effect': 'non-scaling-stroke'
      }));
      if (x >= curVx - step * 0.001 && x <= curVx + curVw + step * 0.001) {
        const txTop = svgElNS('text', {
          'x': x + labelPad, 'y': curVy + fontSvg * 1.15,
          'font-size': fontSvg, 'fill': '$gridLabelFill',
          'font-family': '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
          'font-weight': '700'
        });
        txTop.textContent = fmtCoord(x);
        g.appendChild(txTop);
        const txBottom = svgElNS('text', {
          'x': x + labelPad, 'y': curVy + curVh - fontSvg * 0.4,
          'font-size': fontSvg, 'fill': '$gridLabelFill',
          'font-family': '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
          'font-weight': '700'
        });
        txBottom.textContent = fmtCoord(x);
        g.appendChild(txBottom);
      }
    }

    const y0 = Math.floor(curVy / step) * step;
    const y1 = Math.ceil((curVy + curVh) / step) * step;
    for (let y = y0; y <= y1; y = +(y + step).toFixed(6)) {
      const isAxis = (y === 0);
      g.appendChild(svgElNS('line', {
        'x1': curVx, 'y1': y, 'x2': curVx + curVw, 'y2': y,
        'stroke': isAxis ? '$gridAxisStroke' : '$gridLineStroke',
        'stroke-width': isAxis ? 1.4 : 1,
        'vector-effect': 'non-scaling-stroke'
      }));
      if (y >= curVy - step * 0.001 && y <= curVy + curVh + step * 0.001) {
        const tRight = svgElNS('text', {
          'x': curVx + curVw - labelPad, 'y': y - labelPad,
          'font-size': fontSvg, 'fill': '$gridLabelYFill',
          'font-family': '-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif',
          'font-weight': '700',
          'text-anchor': 'end'
        });
        tRight.textContent = fmtCoord(y);
        g.appendChild(tRight);
      }
    }

    {
      const px = ptrActive ? ptrSxVal : curVx + curVw / 2;
      const py = ptrActive ? ptrSyVal : curVy + curVh / 2;
      g.appendChild(svgElNS('line', {
        'x1': px, 'y1': curVy - step, 'x2': px, 'y2': curVy + curVh + step,
        'stroke': '$gridLabelFill', 'stroke-width': 1, 'stroke-dasharray': '6 4',
        'vector-effect': 'non-scaling-stroke'
      }));
      g.appendChild(svgElNS('line', {
        'x1': curVx - step, 'y1': py, 'x2': curVx + curVw + step, 'y2': py,
        'stroke': '$gridLabelYFill', 'stroke-width': 1, 'stroke-dasharray': '6 4',
        'vector-effect': 'non-scaling-stroke'
      }));
    }
  }

  function renderHud() {
    if (!coordPlaneEnabled) return;
    const hud = document.getElementById('coord-hud');
    if (!hud) return;
    const elX = document.getElementById('coord-x');
    const elY = document.getElementById('coord-y');
    const elSub = document.getElementById('coord-extra');
    let px, py;
    if (ptrActive) {
      px = ptrSxVal;
      py = ptrSyVal;
    } else {
      px = curVx + curVw / 2;
      py = curVy + curVh / 2;
    }
    if (elX) elX.textContent = px.toFixed(2);
    if (elY) elY.textContent = py.toFixed(2);
    const step = gridStep();
    if (elSub) {
      elSub.textContent = (ptrActive ? 'Выбранная точка' : 'Центр · коснитесь карты') + ' · шаг ' + fmtCoord(step) + ' SVG';
    }
  }

  function pinCoordinates(event) {
    if (!coordPlaneEnabled) return;
    const matrix = svg.getScreenCTM();
    if (!matrix || matrix.a * matrix.d === matrix.b * matrix.c) return;
    const point = svg.createSVGPoint();
    point.x = event.clientX;
    point.y = event.clientY;
    const mapped = point.matrixTransform(matrix.inverse());
    if (!Number.isFinite(mapped.x) || !Number.isFinite(mapped.y)) return;
    ptrSxVal = mapped.x;
    ptrSyVal = mapped.y;
    ptrActive = true;
    renderGrid();
    renderHud();
  }

  if (coordPlaneEnabled) {
    const hud = document.getElementById('coord-hud');
    if (hud) { hud.classList.remove('hidden'); }
    renderGrid();
    renderHud();
  }

  // --- Room selection and Info Card ---
  let selectedElement = null;

  function hideCard() {
    roomCard.classList.add('hidden');
    if (selectedElement) {
      selectedElement.classList.remove('selected-room');
      selectedElement = null;
    }
  }

  roomClose.addEventListener('click', (e) => {
    e.stopPropagation();
    hideCard();
  });

  function selectRoom(el) {
    if (selectedElement) {
      selectedElement.classList.remove('selected-room');
    }
    selectedElement = el;
    el.classList.add('selected-room');

    const customIcon = el.getAttribute('data-icon') || '';
    const customDescription = el.getAttribute('data-comment') || '';
    const label = el.getAttribute('aria-label') || '';
    let title = label;
    let subtitle = 'Помещение';
    let icon = '📍';

    if (label.startsWith('Помещение ')) {
      title = label.replace('Помещение ', '').trim();
      if (title.toLowerCase().includes('туалет') || title.toLowerCase().includes('wc')) {
        icon = '🚻';
        subtitle = 'Санитарный узел';
      } else if (title.toLowerCase().includes('столовая') || title.toLowerCase().includes('буфет') || title.toLowerCase().includes('кафе')) {
        icon = '🍽️';
        subtitle = 'Питание';
      } else if (title.toLowerCase().includes('медпункт')) {
        icon = '🏥';
        subtitle = 'Медицинский пункт';
      } else if (campusId === 's-20' && title === '300') {
        icon = '❓';
        subtitle = 'Учебный отдел ИКБ';
      } else if (title.toLowerCase().includes('гардероб')) {
        icon = '🧥';
        subtitle = 'Гардеробная';
      } else if (title === 'ЗЗУС') {
        icon = '🎓';
        subtitle = 'Зал заседаний Ученого совета';
      } else if (campusId === 's-20' && title === 'КПП 1') {
        icon = '🛂';
        subtitle = 'Вход/выход';
      } else if (campusId === 's-20' && title === 'КПП 3') {
        icon = '🛂';
        subtitle = 'Выход';
      } else if (campusId === 's-20' && title === '102') {
        icon = '🛡️';
        subtitle = 'Охрана';
      } else {
        subtitle = 'Аудитория';
      }
    } else if (label.startsWith('Выход')) {
      icon = '🚪';
      title = label;
      subtitle = 'Выход';
    } else if (label.toLowerCase().includes('лестница')) {
      icon = '🪜';
      title = el.getAttribute('data-name') || label;
      subtitle = el.getAttribute('data-comment') || 'Перемещение между этажами';
    } else if (label.toLowerCase().includes('переход')) {
      icon = '🚶';
      title = label;
      subtitle = 'Переход между корпусами';
    } else if (label.toLowerCase().includes('лифт')) {
      icon = '🛗';
      title = label;
      subtitle = 'Лифт';
    }

    if (customIcon) icon = customIcon;
    if (customDescription) subtitle = customDescription;

    roomTitle.textContent = title;
    roomSubtitle.textContent = subtitle;
    if (icon.indexOf('<') === 0) {
      roomIcon.innerHTML = icon;
    } else {
      roomIcon.textContent = icon;
    }
    roomCard.classList.remove('hidden');
  }

  function handleTapTarget(target) {
    if (!target) return;
    if (roomCard.contains(target)) return;
    const interactive = target.closest('g[role="button"], .Room');
    if (interactive && interactive.getAttribute('aria-label')) {
      selectRoom(interactive);
    } else {
      hideCard();
    }
  }

  // --- Touch event handling (Pan & Pinch Zoom) ---
  let touchMode = 0; // 0: idle, 1: pan, 2: pinch
  let touchMoved = false;
  let isPinching = false;

  let panStartX = 0, panStartY = 0;
  let panStartVx = 0, panStartVy = 0;

  let pinchStartDist = 0;
  let pinchStartVw = 0, pinchStartVh = 0;
  let pinchStartVx = 0, pinchStartVy = 0;
  let pinchStartMidX = 0, pinchStartMidY = 0;

  viewport.addEventListener('touchstart', (e) => {
    if (roomCard.contains(e.target)) return;
    window.cancelMapAnimation();
    touchMoved = false;
    // Touch taps are handled below. Suppress the synthetic mouse click after touchend.
    if (e.cancelable) e.preventDefault();

    if (e.touches.length === 1) {
      touchMode = 1;
      panStartX = e.touches[0].clientX;
      panStartY = e.touches[0].clientY;
      panStartVx = curVx;
      panStartVy = curVy;
    } else if (e.touches.length >= 2) {
      touchMode = 2;
      isPinching = true;
      touchMoved = true;
      const t0 = e.touches[0];
      const t1 = e.touches[1];
      pinchStartDist = Math.hypot(t0.clientX - t1.clientX, t0.clientY - t1.clientY);
      pinchStartVw = curVw;
      pinchStartVh = curVh;
      pinchStartVx = curVx;
      pinchStartVy = curVy;
      pinchStartMidX = (t0.clientX + t1.clientX) / 2;
      pinchStartMidY = (t0.clientY + t1.clientY) / 2;
    }
  }, { passive: false });

  viewport.addEventListener('touchmove', (e) => {
    if (roomCard.contains(e.target)) return;
    e.preventDefault();
    const vW = viewport.clientWidth || window.innerWidth;
    const vH = viewport.clientHeight || window.innerHeight;
    if (!vW || !vH) return;

    if (touchMode === 1 && e.touches.length === 1) {
      const dx = e.touches[0].clientX - panStartX;
      const dy = e.touches[0].clientY - panStartY;
      if (Math.hypot(dx, dy) > 6) {
        touchMoved = true;
      }
      const svgDx = dx * (curVw / vW);
      const svgDy = dy * (curVh / vH);
      curVx = panStartVx - svgDx;
      curVy = panStartVy - svgDy;
      applyViewBox();
    } else if (touchMode === 2 && e.touches.length >= 2) {
      touchMoved = true;
      const t0 = e.touches[0];
      const t1 = e.touches[1];
      const curDist = Math.hypot(t0.clientX - t1.clientX, t0.clientY - t1.clientY);
      if (pinchStartDist > 0 && curDist > 0) {
        const curMidX = (t0.clientX + t1.clientX) / 2;
        const curMidY = (t0.clientY + t1.clientY) / 2;

        const scaleFactor = curDist / pinchStartDist;
        let targetVw = pinchStartVw / scaleFactor;
        targetVw = Math.max(minVw, Math.min(maxVw, targetVw));
        const targetVh = targetVw * (vH / vW);

        const fracX = pinchStartMidX / vW;
        const fracY = pinchStartMidY / vH;

        const midDx = (curMidX - pinchStartMidX) * (targetVw / vW);
        const midDy = (curMidY - pinchStartMidY) * (targetVh / vH);

        curVx = pinchStartVx + fracX * (pinchStartVw - targetVw) - midDx;
        curVy = pinchStartVy + fracY * (pinchStartVh - targetVh) - midDy;
        curVw = targetVw;
        curVh = targetVh;
        applyViewBox();
      }
    }
  }, { passive: false });

  let lastTapTime = 0;
  let lastTapX = 0, lastTapY = 0;

  viewport.addEventListener('touchend', (e) => {
    if (roomCard.contains(e.target) || !touchMode) return;
    if (e.touches.length === 1) {
      // Transition from 2 fingers to 1 finger smoothly without jumping
      touchMode = 1;
      panStartX = e.touches[0].clientX;
      panStartY = e.touches[0].clientY;
      panStartVx = curVx;
      panStartVy = curVy;
      touchMoved = true;
    } else if (e.touches.length === 0) {
      if (!touchMoved && !isPinching) {
        const touch = e.changedTouches[0];
        const now = Date.now();
        const isDoubleTap = (now - lastTapTime < 300) && (Math.hypot(touch.clientX - lastTapX, touch.clientY - lastTapY) < 40);
        lastTapTime = now;
        lastTapX = touch.clientX;
        lastTapY = touch.clientY;

        if (isDoubleTap) {
          if (curVw < initialVw * 0.75) {
            fitToScreen(true);
          } else {
            zoomAt(touch.clientX, touch.clientY, 2.5, true);
          }
        } else {
          pinCoordinates(touch);
          const target = document.elementFromPoint(touch.clientX, touch.clientY);
          handleTapTarget(target);
        }
      }
      touchMode = 0;
      setTimeout(() => { isPinching = false; }, 80);
    }
  });

  viewport.addEventListener('touchcancel', () => {
    touchMode = 0;
    isPinching = false;
  });

  // --- Mouse events for desktop/emulator preview ---
  let isMouseDown = false;
  let mouseStartX = 0, mouseStartY = 0;
  let mouseStartVx = 0, mouseStartVy = 0;
  let mouseMoved = false;

  viewport.addEventListener('mousedown', (e) => {
    if (roomCard.contains(e.target)) return;
    window.cancelMapAnimation();
    isMouseDown = true;
    mouseMoved = false;
    mouseStartX = e.clientX;
    mouseStartY = e.clientY;
    mouseStartVx = curVx;
    mouseStartVy = curVy;
  });

  window.addEventListener('mousemove', (e) => {
    if (!isMouseDown) return;
    const dx = e.clientX - mouseStartX;
    const dy = e.clientY - mouseStartY;
    if (Math.hypot(dx, dy) > 5) {
      mouseMoved = true;
    }
    const vW = viewport.clientWidth || window.innerWidth;
    const vH = viewport.clientHeight || window.innerHeight;
    const svgDx = dx * (curVw / vW);
    const svgDy = dy * (curVh / vH);
    curVx = mouseStartVx - svgDx;
    curVy = mouseStartVy - svgDy;
    applyViewBox();
  });

  window.addEventListener('mouseup', (e) => {
    if (!isMouseDown) return;
    isMouseDown = false;
    if (!mouseMoved) {
      pinCoordinates(e);
      handleTapTarget(e.target);
    }
  });

  viewport.addEventListener('wheel', (e) => {
    e.preventDefault();
    window.cancelMapAnimation();
    const factor = e.deltaY < 0 ? 1.2 : 0.833;
    zoomAt(e.clientX, e.clientY, factor, false);
  }, { passive: false });

  function focusRooms() {
    if (!focus.length) return;
    const screenToMap = svg.getScreenCTM().inverse();
    let left = Infinity, top = Infinity, right = -Infinity, bottom = -Infinity;
    let textHeight = 0;
    for (const label of focus) {
      // Label coordinates can be local to a transformed group.
      const box = label.getBBox();
      const pad = box.height * 0.28;
      const badge = svgElNS('rect', {
        'class': 'lesson-marker', x: box.x - pad, y: box.y - pad,
        width: box.width + 2 * pad, height: box.height + 2 * pad, rx: pad * 1.5
      });
      if (label.hasAttribute('transform')) badge.setAttribute('transform', label.getAttribute('transform'));
      const m = screenToMap.multiply(label.getScreenCTM());
      textHeight = Math.max(textHeight, box.height * Math.hypot(m.c, m.d));
      for (const x of [box.x - pad, box.x + box.width + pad]) {
        for (const y of [box.y - pad, box.y + box.height + pad]) {
          const px = m.a * x + m.c * y + m.e, py = m.b * x + m.d * y + m.f;
          left = Math.min(left, px); right = Math.max(right, px);
          top = Math.min(top, py); bottom = Math.max(bottom, py);
        }
      }
      label.parentNode.insertBefore(badge, label);
    }
    const ratio = viewport.clientHeight / viewport.clientWidth;
    // Keep landmarks in view and the room number legible even for long room codes.
    const w = Math.max(minVw, (right - left) * 3, (bottom - top) * 3 / ratio,
      Math.min(viewport.clientWidth, 680) * textHeight / 21);
    const h = w * ratio;
    animateTo((left + right - w) / 2, (top + bottom - h) / 2, w, h, 450);
  }

  let previousWidth = 0, previousHeight = 0;
  function resizeMap() {
    const w = viewport.clientWidth, h = viewport.clientHeight;
    if (!w || !h || (w === previousWidth && h === previousHeight)) return;
    if (!previousWidth) {
      fitToScreen(false);
      focusRooms();
    } else {
      // Keep the map point under the centre and the scale in SVG units per CSS pixel.
      window.cancelMapAnimation();
      const cx = curVx + curVw / 2, cy = curVy + curVh / 2;
      calcInitialView();
      curVw = Math.min(maxVw, Math.max(minVw, curVw * w / previousWidth));
      curVh = curVw * h / w;
      curVx = cx - curVw / 2; curVy = cy - curVh / 2;
      touchMode = 0;
      isPinching = isMouseDown = false;
      applyViewBox();
    }
    previousWidth = w;
    previousHeight = h;
  }
  resizeMap();
  if (typeof ResizeObserver !== 'undefined') {
    new ResizeObserver(resizeMap).observe(viewport);
  } else {
    window.addEventListener('resize', resizeMap);
    window.addEventListener('load', resizeMap);
  }
</script>
</body>
</html>
""".trimIndent()
    }

    private fun cssRgba(hex: String, alpha: Double): String {
        val h = hex.removePrefix("#")
        if (h.length < 6) return hex
        val r = h.substring(0, 2).toInt(16)
        val g = h.substring(2, 4).toInt(16)
        val b = h.substring(4, 6).toInt(16)
        return "rgba($r, $g, $b, $alpha)"
    }
}
