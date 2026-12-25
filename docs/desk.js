const el = id => document.getElementById(id);
const cause = {pool:'Database pool', release:'Bad release', upstream:'External API', unknown:'Insufficient evidence'};
function make(tag, text, cls='') {
  const node = document.createElement(tag);
  node.textContent = text;
  node.className = cls;
  return node;
}
function start({model, results, run, policy}) {
  let active = 0;
  el('policy').textContent = policy;
  el('run').textContent = model + '  /  View recorded run ↗';
  if (/^\d+$/.test(run)) el('run').href = 'https://github.com/rsreehari18/signaldesk/actions/runs/' + run;
  el('lab').hidden = false;
  results.forEach(({incident}, i) => {
    const button = make('button',String(i+1).padStart(2,'0')+'   '+incident.title);
    button.onclick = () => { active = i; render(); };
    el('cases').append(button);
  });
  function render() {
    const strict = el('strict').checked;
    const pass = t => strict ? t.supported : t.correct;
    const row = results[active], incident = row.incident;
    el('metric').textContent = strict ? 'SUPPORTED VERDICTS' : 'CORRECT DIAGNOSES';
    el('alert').textContent = '02   /   '+incident.alert;
    el('truth').textContent = 'Expected · '+cause[incident.expected];
    el('count').textContent = (active+1)+' of '+results.length;
    Array.from(el('cases').children).forEach((b,i)=>b.setAttribute('aria-pressed', i===active));
    for (const id of ['bars','pair','evidence']) el(id).replaceChildren();
    for (const key of ['baseline','enriched']) {
      const t = row[key], name = key==='baseline'?'Alert only':'With telemetry';
      const total = results.filter(r=>pass(r[key])).length;
      const line = make('div','',key);
      line.append(make('span',name));
      results.forEach((r,i)=>line.append(make('i','',(pass(r[key])?'hit ':'')+(active===i?'current':''))));
      line.append(make('b',total+'/'+results.length));
      el('bars').append(line);
      const card = make('article','',key);
      card.append(make('strong',pass(t)?'Pass':'Miss',pass(t)?'yes':'no'),make('small',name.toUpperCase()),
        make('h2',cause[t.answer.cause]),make('p',t.answer.explanation),
        make('code','Cited '+t.answer.citation+'   ·   '+t.inputTokens+' in / '+t.outputTokens+' out   ·   '+(t.millis/1000).toFixed(2)+' s'));
      el('pair').append(card);
    }
    for (const r of [...row.enriched.context,...incident.records.filter(r=>!row.enriched.context.some(c=>c.id===r.id))]) {
      const used = row.enriched.context.some(c=>c.id===r.id);
      const div = make('div','',used?'':'excluded');
      div.append(make('b',r.id+' / '+r.source),make('span',r.text),make('code',incident.support.includes(r.id)?'Accepted citation':used?r.id==='A'?'Both prompts':'Enriched only':r.service!=='checkout'?'Other service':'Stale'));
      el('evidence').append(div);
    }
  }
  el('strict').onchange = render;
  render();
}
fetch('report.json').then(r=>r.json()).then(start).catch(e=>{el('run').textContent='Replay unavailable. Reload to retry.';console.error(e)});
