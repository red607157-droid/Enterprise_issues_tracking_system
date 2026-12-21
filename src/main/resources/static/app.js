const $=s=>document.querySelector(s),esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const dt=s=>s?String(s).replace('T',' ').slice(0,16):'',items=d=>(d&&d.content)||[],go=h=>location.hash===h?route():(location.hash=h);
const NEXT={OPEN:['IN_PROGRESS'],IN_PROGRESS:['OPEN','IN_REVIEW'],IN_REVIEW:['IN_PROGRESS','DONE'],DONE:['OPEN']};
const ST=Object.keys(NEXT),PR=['LOW','MEDIUM','HIGH','CRITICAL'],ROLES=['ADMIN','PROJECT_MANAGER','DEVELOPER','REPORTER'];
const opts=(a,sel)=>a.map(x=>`<option ${x===sel?'selected':''}>${x}</option>`).join('');
const table=(h,rows)=>`<table><tr>${h.map(x=>`<th>${x}</th>`).join('')}</tr>${rows.map(r=>`<tr>${r.map(c=>`<td>${esc(c)}</td>`).join('')}</tr>`).join('')}</table>`;
const S={t:localStorage.t||'',r:localStorage.r||''},FILES={};let tab='issues',filt='';
function toast(m,bad){const e=$('#toast');e.textContent=m;e.className=bad?'bad show':'show';clearTimeout(toast.i);toast.i=setTimeout(()=>e.className='',4000)}
function save(d){S.t=d.accessToken;S.r=d.refreshToken;localStorage.t=S.t;localStorage.r=S.r}
function logout(){if(S.r)fetch('/auth/logout',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({refreshToken:S.r})});S.t=S.r='';localStorage.clear();go('#/login')}
async function api(path,o={},retry=true){
  const h={};if(S.t)h.Authorization='Bearer '+S.t;if(o.body)h['Content-Type']='application/json';
  const r=await fetch(path,{method:o.method||'GET',headers:h,body:o.form||(o.body&&JSON.stringify(o.body))});
    if(r.status===401&&retry&&S.r&&!path.startsWith('/auth/')){
      if(await refresh())return api(path,o,false);
      logout();throw new Error('Session expired, please sign in again');
    }
  if(r.status===204)return null;
  const d=(r.headers.get('content-type')||'').includes('json')?await r.json():null;
  if(!r.ok){const e=new Error((d&&(d.message||d.error))||r.statusText);e.status=r.status;e.errors=d&&d.errors;throw e}
  return d;
}
async function run(fn){try{await fn()}catch(x){toast(x.message+(x.errors?': '+x.errors.join(', '):''),1)}}
async function badge(){if(!S.t)return;try{$('#badge').textContent=(await api('/notifications/unread-count'))||''}catch{}}

const V={},T={};
V.login=()=>{$('#app').innerHTML=`<div class=auth><form data-do=login><h2>Sign in</h2><input name=email type=email placeholder=Email required><input name=password type=password placeholder=Password required><button>Sign in</button></form>
<form data-do=register><h2>Register</h2><input name=fullName placeholder="Full name" required><input name=email type=email placeholder=Email required><input name=password type=password placeholder="Password (6+ chars)" required><button>Create account</button></form></div>`};
V.projects=async()=>{const p=items(await api('/projects?size=100'));
  $('#app').innerHTML=`<h2>Projects</h2><div class=grid>${p.map(x=>`<a class=card href="#/p/${x.id}"><b>${esc(x.key)}</b> ${esc(x.name)}<small>${esc(x.description)}</small></a>`).join('')||'<p>No projects yet.</p>'}</div>
<h3>New project</h3><form data-do=project class=row><input name=key placeholder="Key (3-20)" required><input name=name placeholder="Name (3-20)" required><input name=description placeholder=Description><button>Create</button></form>`};
V.p=async id=>{
  $('#app').innerHTML=`<h2 id=pt>Project #${id}</h2><div class=tabs>${['issues','members','labels','dashboard','activity'].map(t=>`<button type=button data-do=tab data-arg=${t} class="${t===tab?'on':''}">${t}</button>`).join('')}</div><div id=tabc>Loading…</div>`;
  const p=await api('/projects/'+id);$('#pt').textContent=p.key+' · '+p.name;
  try{await T[tab](id)}catch(e){$('#tabc').innerHTML=`<p class=err>${esc(e.message)}</p>`}
};
T.issues=async id=>{
  const d=items(await api(`/projects/${id}/issues?size=100&${filt}`));
  $('#tabc').innerHTML=`<form data-do=filter data-arg=${id} class=row><select name=priority><option value="">any priority</option>${opts(PR)}</select><input name=assigneeId placeholder="Assignee id" size=8><input name=labelId placeholder="Label id" size=8><input name=q placeholder=Search><button>Filter</button></form>
<div class=board>${ST.map(s=>{const g=d.filter(i=>i.issueStatus===s);return `<div class=col><h3>${s.replace('_',' ')} <small>${g.length}</small></h3>${g.map(i=>`<a class="card p-${i.issuePriority}" href="#/i/${i.id}">${esc(i.title)}<small>#${i.id} · ${i.issuePriority} · ${i.assigneeId?'@'+i.assigneeId:'unassigned'}</small></a>`).join('')}</div>`}).join('')}</div>
<h3>New issue</h3><form data-do=issue data-arg=${id} class=row><input name=title placeholder=Title required><select name=type>${opts(['BUG','FEATURE','TASK'])}</select><select name=issuePriority>${opts(PR,'MEDIUM')}</select><input name=assigneeId placeholder="Assignee id" size=8><input name=dueDate type=datetime-local required><input name=description placeholder=Description><button>Create</button></form>`;
};
T.members=async id=>{$('#tabc').innerHTML=`<p>The API has no member list, so look a member up by user id.</p>
<form data-do=member data-arg=${id} class=row><input name=userId type=number placeholder="User id" required><select name=role>${opts(ROLES,'DEVELOPER')}</select><button>Add member</button></form>
<form data-do=lookup data-arg=${id} class=row><input name=userId type=number placeholder="User id" required><button>Look up</button></form><div id=mres></div>`};
T.labels=async id=>{const l=items(await api(`/projects/${id}/labels?size=100`));
  $('#tabc').innerHTML=`<p>${l.map(x=>`<span class=chip style="border-color:${esc(x.color)}">#${x.id} ${esc(x.name)} <button type=button data-do=dlabel data-arg=${x.id}>×</button></span>`).join('')||'No labels.'}</p>
<form data-do=label data-arg=${id} class=row><input name=name placeholder=Name required><input name=color placeholder="Color (red, #09f)" required><button>Add label</button></form>`};
T.dashboard=async id=>{
  const b=`/projects/${id}/dashboard/`,f=x=>x.toLocaleDateString('sv');
  const[s,wl,bd]=await Promise.all([api(b+'issues-by-status'),api(b+'issues-by-assignee'),api(b+`burndown?from=${f(new Date(Date.now()-13*864e5))}&to=${f(new Date())}`)]);
  const P=bd.points,m=Math.max(1,...P.map(p=>p.remaining)),pts=P.map((p,i)=>`${(i/(P.length-1||1)*600).toFixed(1)},${(116-p.remaining/m*112).toFixed(1)}`).join(' ');
  $('#tabc').innerHTML=`<h3>By status (${s.total})</h3>${s.statuses.map(x=>`<div class=bar><span>${x.status}</span><i style="width:${s.total?x.count/s.total*100:0}%"></i><b>${x.count}</b></div>`).join('')}
<h3>Workload</h3>${table(['Assignee','Total','Open'],wl.map(x=>[x.assigneeName+(x.assigneeId?' #'+x.assigneeId:''),x.total,x.open]))}
<h3>Burndown, last 14 days (remaining issues)</h3><svg viewBox="0 0 600 120" class=chart><polyline points="${pts}" fill=none stroke=currentColor stroke-width=2 /></svg>
<small>${P[0].date} to ${P[P.length-1].date}. Only counts issues created after auditing began.</small>`;
};
T.activity=async id=>{const a=items(await api(`/projects/${id}/activity?size=40`));
  $('#tabc').innerHTML=table(['When','Entity','Action','By','Details'],a.map(x=>[dt(x.createdAt),x.entityType+' #'+x.entityId,x.action,'#'+x.actorId,x.details]))};
V.i=async id=>{
  const i=await api('/issues/'+id);
  const[c,l,pl,at,ac]=await Promise.all([api(`/issues/${id}/comments?size=100`),api(`/issues/${id}/labels?size=100`),api(`/projects/${i.projectId}/labels?size=100`),api(`/issues/${id}/attachments?size=50`),api(`/issues/${id}/activity?size=15`)]);
  const L=items(l),free=items(pl).filter(x=>!L.some(y=>y.id===x.id));
  $('#app').innerHTML=`<a href="#/p/${i.projectId}">← back to project</a><h2>#${i.id} ${esc(i.title)}</h2>
<form data-do=update data-arg=${id} class=edit><input type=hidden name=projectId value=${i.projectId}><input type=hidden name=dueOrig value="${esc(i.dueDate)}">
<input class=wide name=title value="${esc(i.title)}" required><input class=wide name=description value="${esc(i.description)}" placeholder=Description>
<input name=type value="${esc(i.type)}" required><select name=issueStatus>${opts([i.issueStatus,...NEXT[i.issueStatus]],i.issueStatus)}</select><select name=issuePriority>${opts(PR,i.issuePriority)}</select>
<input name=assigneeId type=number value="${i.assigneeId??''}" placeholder="Assignee id"><input name=dueDate type=datetime-local value="${esc(String(i.dueDate).slice(0,16))}" required>
<span><button>Save</button> <button type=button class=danger data-do=delissue data-arg="${id}:${i.projectId}">Delete</button></span></form>
<p>Reporter #${i.reporterId} · created ${dt(i.createdAt)}</p>
<h3>Labels</h3><p>${L.map(x=>`<span class=chip style="border-color:${esc(x.color)}">${esc(x.name)} <button type=button data-do=detach data-arg="${id}:${x.id}">×</button></span>`).join('')||'None.'}</p>
<form data-do=attach data-arg=${id} class=row><select name=labelId>${free.map(x=>`<option value=${x.id}>${esc(x.name)}</option>`).join('')}</select><button>Add label</button></form>
<h3>Comments</h3>${items(c).map(x=>`<div class="cm ${x.parentCommentId?'reply':''}"><small>#${x.authorId} · ${dt(x.createdAt)}</small><p>${esc(x.body)}</p><button type=button data-do=reply data-arg=${x.id}>reply</button> <button type=button class=danger data-do=dcomment data-arg=${x.id}>delete</button></div>`).join('')||'<p>No comments.</p>'}
<form id=cform data-do=comment data-arg=${id} class=row><input type=hidden name=parentCommentId><input name=body placeholder="Write a comment" maxlength=1000 required><button>Post</button></form>
<h3>Attachments</h3><ul>${items(at).map(x=>{FILES[x.id]=x.originalFilename;return `<li>${esc(x.originalFilename)} (${x.fileSize} B) <button type=button data-do=dl data-arg=${x.id}>download</button> <button type=button class=danger data-do=dattach data-arg=${x.id}>delete</button></li>`}).join('')||'<li>None.</li>'}</ul>
<form data-do=upload data-arg=${id} class=row><input type=file name=file required><button>Upload</button></form>
<h3>Activity</h3>${table(['When','Action','By','Details'],items(ac).map(x=>[dt(x.createdAt),x.entityType+' '+x.action,'#'+x.actorId,x.details]))}`;
};
V.n=async()=>{const n=items(await api('/notifications?size=50'));
  $('#app').innerHTML=`<h2>Notifications</h2><button type=button data-do=readall>Mark all read</button>${n.map(x=>`<div class="cm ${x.read?'':'unread'}"><a href="#/${x.issueId?'i/'+x.issueId:'n'}">${esc(x.message)}</a> <small>${dt(x.createdAt)}</small> ${x.read?'':`<button type=button data-do=read data-arg=${x.id}>read</button>`}</div>`).join('')||'<p>Nothing yet.</p>'}`;badge()};

const due=(v,o)=>o&&v===o.slice(0,16)?o:(v.length===16?v+':00':v);
const H={
  async login(d){save(await api('/auth/login',{method:'POST',body:d}));badge();go('#/projects')},
  async register(d){await api('/auth/register',{method:'POST',body:d});await H.login({email:d.email,password:d.password})},
  logout,
  async project(d){go('#/p/'+(await api('/projects',{method:'POST',body:d})).id)},
  tab(_,a){tab=a;route()},
  filter(d){filt=new URLSearchParams(Object.entries(d).filter(([,v])=>v)).toString();route()},
  async issue(d,id){const b={projectId:+id,title:d.title,type:d.type,issuePriority:d.issuePriority,description:d.description,dueDate:due(d.dueDate)};
    if(d.assigneeId)b.assigneeId=+d.assigneeId;go('#/i/'+(await api('/issues',{method:'POST',body:b})).id)},
  async member(d,id){await api(`/projects/${id}/users`,{method:'POST',body:{userId:+d.userId,role:d.role}});toast('Member added')},
  async lookup(d,id){const m=await api(`/projects/${id}/users/${d.userId}`),a=`${id}:${d.userId}`;
    $('#mres').innerHTML=`<p>User #${esc(d.userId)} · ${m.role} · since ${dt(m.createdAt)}</p><form data-do=role data-arg="${a}" class=row><select name=role>${opts(ROLES,m.role)}</select><button>Change role</button></form><button type=button class=danger data-do=rm data-arg="${a}">Remove (unassigns their issues)</button>`},
  async role(d,a){const[id,u]=a.split(':');await api(`/projects/${id}/users/${u}`,{method:'PUT',body:{userId:+u,role:d.role}});toast('Role updated')},
  async rm(_,a){const[id,u]=a.split(':');if(!confirm('Remove user #'+u+'?'))return;await api(`/projects/${id}/users/${u}`,{method:'DELETE'});$('#mres').innerHTML='';toast('Member removed')},
  async label(d,id){await api('/labels',{method:'POST',body:{name:d.name,color:d.color,projectId:+id}});route()},
  async dlabel(_,a){await api('/labels/'+a,{method:'DELETE'});route()},
  async update(d,id){await api('/issues/'+id,{method:'PUT',body:{projectId:+d.projectId,title:d.title,description:d.description,type:d.type,issueStatus:d.issueStatus,issuePriority:d.issuePriority,assigneeId:d.assigneeId?+d.assigneeId:null,dueDate:due(d.dueDate,d.dueOrig)}});toast('Saved');route()},
  async delissue(_,a){const[id,p]=a.split(':');if(!confirm('Delete this issue?'))return;await api('/issues/'+id,{method:'DELETE'});go('#/p/'+p)},
  async attach(d,id){if(d.labelId){await api(`/issues/${id}/labels/${d.labelId}`,{method:'POST'});route()}},
  async detach(_,a){const[id,l]=a.split(':');await api(`/issues/${id}/labels/${l}`,{method:'DELETE'});route()},
  async comment(d,id){await api('/comments',{method:'POST',body:{body:d.body,issueId:+id,parentCommentId:d.parentCommentId?+d.parentCommentId:null}});route()},
  reply(_,a){const f=$('#cform');f.parentCommentId.value=a;f.body.focus();toast('Replying to comment #'+a)},
  async dcomment(_,a){if(confirm('Delete comment?')){await api('/comments/'+a,{method:'DELETE'});route()}},
  async upload(d,id,f){await api(`/issues/${id}/attachments`,{method:'POST',form:new FormData(f)});route()},
  async dattach(_,a){if(confirm('Delete attachment?')){await api('/attachments/'+a,{method:'DELETE'});route()}},
  async dl(_,a){const r=await fetch(`/attachments/${a}/content`,{headers:{Authorization:'Bearer '+S.t}});if(!r.ok)throw new Error('Download failed ('+r.status+')');
    const u=URL.createObjectURL(await r.blob()),l=document.createElement('a');l.href=u;l.download=FILES[a]||'file';l.click();URL.revokeObjectURL(u)},
  async read(_,a){await api(`/notifications/${a}/read`,{method:'PATCH'});route()},
  async readall(){await api('/notifications/read-all',{method:'POST'});route()}
};
document.addEventListener('submit',e=>{e.preventDefault();const f=e.target;if(f.dataset.do)run(()=>H[f.dataset.do](Object.fromEntries(new FormData(f)),f.dataset.arg,f))});
document.addEventListener('click',e=>{const b=e.target.closest('button[data-do]');if(b)run(()=>H[b.dataset.do]({},b.dataset.arg,b))});
let refreshing=null;
function refresh(){
  return refreshing||(refreshing=fetch('/auth/refresh',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({refreshToken:S.r})})
    .then(async f=>{if(!f.ok)return false;save(await f.json());return true})
    .finally(()=>{refreshing=null}));
}
async function route(){
  const a=location.hash.split('/')[1],b=location.hash.split('/')[2];
  if(!S.t&&a!=='login'){go('#/login');return}
  $('nav').hidden=!S.t;
  try{await(V[a]||V.projects)(b)}catch(e){if(e.status===403||e.status===404)$('#app').innerHTML=`<p class=err>${esc(e.message)}</p>`;else toast(e.message,1)}
}
addEventListener('hashchange',route);setInterval(badge,30000);route();badge();