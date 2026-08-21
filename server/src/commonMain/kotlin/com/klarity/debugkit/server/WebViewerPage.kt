package com.klarity.debugkit.server

/**
 * The browser page served at `/`. It's a "dumb terminal": opens a WebSocket to `/events`,
 * receives the full event list as JSON on every change, and re-renders. No state of its own.
 *
 * (Plain string concatenation in the JS — no backticks/`${}` — to avoid clashing with
 * Kotlin's own string templating inside this raw string.)
 */
internal val WEB_VIEWER_HTML: String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8"/>
<title>Klarity Debug Toolkit — Web Viewer</title>
<style>
 body { font-family: -apple-system, system-ui, sans-serif; margin: 16px; background:#fafafa; color:#222; }
 h2 { font-weight:600; margin-bottom:4px; }
 #status { font-size:12px; color:#999; margin-bottom:12px; }
 table { width:100%; border-collapse:collapse; }
 th,td { text-align:left; padding:6px 10px; border-bottom:1px solid #eee; font-size:14px; }
 th { color:#888; font-weight:600; }
 td.status { font-weight:700; width:48px; }
 .mono { font-family: ui-monospace, Menlo, monospace; }
 .dur { color:#999; }
 tr.row { cursor:pointer; }
 tr.detail td { background:#f4f4f4; white-space:pre-wrap; font-family:ui-monospace,Menlo,monospace; font-size:12px; }
 .tabs { margin-bottom:8px; }
 .tab { display:inline-block; padding:4px 10px; margin-right:4px; cursor:pointer; border:1px solid #ddd; border-radius:6px; font-family:-apple-system,system-ui,sans-serif; font-size:12px; color:#555; background:#fff; }
 .tab.active { background:#1565C0; color:#fff; border-color:#1565C0; }
 .s2{color:#2E7D32}.s3{color:#1565C0}.s4{color:#E65100}.s5{color:#C62828}
</style>
</head>
<body>
<h2>Network <span id="count">0</span></h2>
<div id="status">connecting…</div>
<input id="filter" oninput="render(lastEvents)" placeholder="filter by method / url / status / message"
       style="width:100%;box-sizing:border-box;padding:6px 10px;margin:8px 0;border:1px solid #ddd;border-radius:6px;font-size:14px;"/>
<table>
 <thead><tr><th>Status</th><th>Method</th><th>URL</th><th>Time</th></tr></thead>
 <tbody id="rows"></tbody>
</table>
<script>
 var expanded = {};
 var tabOf = {};
 var lastEvents = [];
 function cls(code){ if(code==null) return ''; if(code<300) return 's2'; if(code<400) return 's3'; if(code<500) return 's4'; return 's5'; }
 function esc(s){ return (s==null?'':String(s)).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;'); }
 function headersText(h){ if(!h) return ''; return Object.keys(h).map(function(k){ return k+': '+h[k]; }).join('\n'); }
 function pretty(s){ if(s==null||s==='') return s; try { return JSON.stringify(JSON.parse(s), null, 2); } catch(e){ return s; } }
 function bodyText(b, trunc){ if(b==null||b==='') return '(none)'; var p = pretty(b); return trunc ? p + '\n… (truncated)' : p; }
 function setTab(id, name){ tabOf[id] = name; render(lastEvents); }
 function tabBar(id, active){
   var names = [['req','Request'],['headers','Headers'],['body','Body'],['curl','cURL']];
   var h = '<div class="tabs">';
   for (var j=0;j<names.length;j++){
     var k = names[j][0];
     h += '<span class="tab'+(k===active?' active':'')+'" onclick="setTab(\''+id+'\',\''+k+'\')">'+names[j][1]+'</span>';
   }
   return h + '</div>';
 }
 function curlText(ev){
   var s = 'curl -X ' + (ev.method||'GET');
   var h = ev.requestHeaders || {};
   Object.keys(h).forEach(function(k){ s += " \\\n  -H '" + k + ': ' + h[k] + "'"; });
   if (ev.requestBody) s += " \\\n  --data '" + ev.requestBody + "'";
   s += " \\\n  '" + (ev.url||'') + "'";
   return s;
 }
 function matches(ev, q){ if(!q) return true; return ((ev.url||'')+' '+(ev.method||'')+' '+(ev.statusCode||'')+' '+(ev.message||'')+' '+(ev.screen||'')+' '+(ev.name||'')+' '+(ev.sessionId||'')+' '+(ev.userId||'')).toLowerCase().indexOf(q) >= 0; }
 function render(events){
   lastEvents = events;
   var q = (document.getElementById('filter').value || '').toLowerCase();
   var shown = events.filter(function(ev){ return matches(ev, q); });
   document.getElementById('count').textContent = q ? (shown.length + ' / ' + events.length) : events.length;
   var rows = document.getElementById('rows');
   rows.innerHTML = '';
   for (var i=0;i<shown.length;i++){
     var ev = shown[i];
     if (ev.type === 'http'){
       var tr = document.createElement('tr');
       tr.className = 'row';
       tr.innerHTML = '<td class="status '+cls(ev.statusCode)+'">'+esc(ev.statusCode)+'</td>'
         + '<td>'+esc(ev.method)+'</td>'
         + '<td class="mono">'+esc(ev.url)+'</td>'
         + '<td class="dur">'+esc(ev.durationMs)+'ms</td>';
       (function(id){ tr.onclick = function(){ expanded[id] = !expanded[id]; render(lastEvents); }; })(ev.id);
       rows.appendChild(tr);
       if (expanded[ev.id]){
         var d = document.createElement('tr'); d.className = 'detail';
         var t = tabOf[ev.id] || 'req';
         var content;
         if (t === 'headers'){
           content = 'Request headers\n' + esc(headersText(ev.requestHeaders) || '(none)')
             + '\n\nResponse headers\n' + esc(headersText(ev.responseHeaders) || '(none)');
         } else if (t === 'body'){
           content = 'Request body\n' + esc(bodyText(ev.requestBody, ev.requestBodyTruncated))
             + '\n\nResponse body\n' + esc(bodyText(ev.responseBody, ev.responseBodyTruncated));
         } else if (t === 'curl'){
           content = esc(curlText(ev));
         } else {
           content = 'Method   ' + esc(ev.method)
             + '\nURL      ' + esc(ev.url)
             + '\nStatus   ' + esc(ev.statusCode == null ? '(no response)' : ev.statusCode)
             + '\nDuration ' + esc(ev.durationMs) + ' ms';
         }
         d.innerHTML = '<td colspan="4">' + tabBar(ev.id, t) + content + '</td>';
         rows.appendChild(d);
       }
     } else if (ev.type === 'crash'){
       var trc = document.createElement('tr'); trc.className = 'row';
       trc.innerHTML = '<td class="status s5">CRASH</td><td colspan="3" class="mono">'
         + esc(ev.errorType) + (ev.message ? ' — ' + esc(ev.message) : '') + '</td>';
       (function(id){ trc.onclick = function(){ expanded[id] = !expanded[id]; render(lastEvents); }; })(ev.id);
       rows.appendChild(trc);
       if (expanded[ev.id]){
         var dc = document.createElement('tr'); dc.className = 'detail';
         var crumbs = (ev.breadcrumbs && ev.breadcrumbs.length)
           ? 'Breadcrumbs\n' + esc(ev.breadcrumbs.join('\n')) + '\n\nStack trace\n' : '';
         dc.innerHTML = '<td colspan="4">' + crumbs + esc(ev.stackTrace || '') + '</td>';
         rows.appendChild(dc);
       }
     } else if (ev.type === 'nav'){
       var trn = document.createElement('tr');
       trn.innerHTML = '<td class="status s3">NAV</td><td colspan="3" class="mono">'
         + (ev.previousScreen ? esc(ev.previousScreen) + ' &rarr; ' : '') + '<b>' + esc(ev.screen) + '</b></td>';
       rows.appendChild(trn);
     } else if (ev.type === 'action'){
       var tra = document.createElement('tr'); tra.className = 'row';
       var props = ev.properties && Object.keys(ev.properties).length
         ? Object.keys(ev.properties).map(function(k){ return k+'='+ev.properties[k]; }).join('  ') : '';
       tra.innerHTML = '<td class="status s2">ACT</td><td colspan="2" class="mono"><b>' + esc(ev.name) + '</b>'
         + (ev.screen ? ' <span class="dur">@ ' + esc(ev.screen) + '</span>' : '') + '</td>'
         + '<td class="dur">' + esc(props) + '</td>';
       rows.appendChild(tra);
     } else if (ev.type === 'session'){
       var trs = document.createElement('tr');
       trs.innerHTML = '<td class="status">&#9654;</td><td colspan="3" class="mono">'
         + 'session ' + esc(ev.sessionId) + ' &middot; ' + esc(ev.osName) + ' ' + esc(ev.osVersion)
         + ' &middot; ' + esc(ev.deviceModel) + (ev.userId ? ' &middot; user ' + esc(ev.userId) : '') + '</td>';
       trs.style.borderTop = '2px solid #bbb';
       rows.appendChild(trs);
     } else if (ev.type === 'log'){
       var tr2 = document.createElement('tr');
       tr2.innerHTML = '<td>LOG</td><td colspan="3" class="mono">'+esc(ev.message)+'</td>';
       rows.appendChild(tr2);
     }
   }
 }
 var ws = new WebSocket('ws://' + location.host + '/events' + location.search);
 ws.onopen    = function(){ document.getElementById('status').textContent = 'connected — live'; };
 ws.onclose   = function(){ document.getElementById('status').textContent = 'disconnected'; };
 ws.onmessage = function(e){ render(JSON.parse(e.data)); };
</script>
</body>
</html>
""".trimIndent()
