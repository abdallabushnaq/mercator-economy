package de.bushnaq.abdalla.economy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

/** Writes a self contained html page with one chart per question. */
public final class Report {
    /** one chart, a value for every month */
    public record Series(String title, String unit, double[] months) {
        public static <T> Series of(String title, String unit, List<T> history, ToDoubleFunction<T> f) {
            return new Series(title, unit, history.stream().mapToDouble(f).toArray());
        }
    }

    /** something that happened, shown in the list below the charts and, if important, as a line in all charts */
    public record Mark(int month, boolean important, String text) {
    }

    private static String text(String s) {
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'").replace("<", "\\u003c").replace("\n", " ") + "'";
    }

    private static String data(Series s) {
        StringBuilder b = new StringBuilder("{t:" + text(s.title) + ",u:'" + s.unit + "',v:[");
        for (int i = 0; i + 12 <= s.months.length; i += 12) {
            double avg = Arrays.stream(s.months, i, i + 12).average().orElse(0);
            b.append(i == 0 ? "" : ",").append(Double.isFinite(avg) ? String.format(Locale.ROOT, "%.4f", avg) : "null");
        }
        return b.append("]}").toString();
    }

    public static void write(Path file, String title, List<MonthStats> h) throws IOException {
        write(file, title, List.of(//
                Series.of("Employment", "%", h, s -> 100 * s.employment()), //
                Series.of("Goods consumed per household and month", "", h, MonthStats::consumption), //
                Series.of("Price of one unit", "", h, MonthStats::price), //
                Series.of("Goods an average monthly wage buys", "", h, MonthStats::realWage), //
                Series.of("Planned purchases that failed", "%", h, s -> 100 * s.unmet()), //
                Series.of("Inequality of money (Gini, 0 = equal)", "", h, MonthStats::gini), //
                Series.of("Consumption of the poorest 5% compared to the average", "%", h, s -> 100 * s.poorest()), //
                Series.of("Firms without workers", "", h, MonthStats::emptyFirms), //
                Series.of("Largest firm, share of all households", "%", h, s -> 100 * s.largestFirm())), List.of());
    }

    public static void write(Path file, String title, List<Series> series, List<Mark> marks) throws IOException {
        String data = series.stream().map(Report::data).collect(Collectors.joining(",", "[", "]"));
        String list = marks.stream().map(m -> "[" + m.month + "," + (m.important ? 1 : 0) + "," + text(m.text) + "]").collect(Collectors.joining(",", "[", "]"));
        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.writeString(file, PAGE.replace("@TITLE@", title).replace("@DATA@", data).replace("@MARKS@", list));
    }

    private static final String PAGE = """
            <!DOCTYPE html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>@TITLE@</title><style>
            :root{color-scheme:light;--bg:#f6f6f6;--card:#fff;--ink:#191919;--mute:#666;--grid:#e4e4e4;--s1:#257de0}
            @media(prefers-color-scheme:dark){:root{color-scheme:dark;--bg:#101010;--card:#191919;--ink:#efefef;--mute:#9c9c9c;--grid:#333;--s1:#338ced}}
            body{margin:0;padding:24px;background:var(--bg);color:var(--ink);font:14px system-ui,sans-serif}h1{font-size:20px;margin:0 0 4px}p{color:var(--mute);margin:0 0 16px}
            main{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,440px),1fr));gap:16px}section{background:var(--card);border-radius:8px;padding:14px;min-width:0}
            h2{font-size:14px;margin:0;display:flex;justify-content:space-between;gap:12px}h2 span{font-variant-numeric:tabular-nums;white-space:nowrap}svg{width:100%;height:auto;display:block;touch-action:pan-y}
            text{fill:var(--mute);font-size:11px}details{margin-top:20px}div.t{overflow:auto;max-height:60vh}td,th{text-align:right;padding:3px 10px;font-variant-numeric:tabular-nums}th{position:sticky;top:0;background:var(--bg);font-weight:600}
            </style></head><body><h1>@TITLE@</h1><p>Yearly averages. Move over a chart to read all charts at the same year.</p><main></main><div id="ev"></div><details><summary>Show as table</summary><div class="t"></div></details><script>
            const D=@DATA@,E=@MARKS@,W=460,H=180,L=44,R=8,T=12,B=22,N=D[0].v.length,main=document.querySelector('main'),hov=[];
            const x=i=>L+(W-L-R)*i/Math.max(1,N-1),fmt=(v,u)=>v==null?'-':(Math.abs(v)>=100?v.toFixed(0):Math.abs(v)>=10?v.toFixed(1):v.toFixed(2))+u;
            const el=(p,n,a,t)=>{const e=document.createElementNS('http://www.w3.org/2000/svg',n);for(const k in a)e.setAttribute(k,a[k]);if(t!=null)e.textContent=t;p.append(e);return e};
            for(const d of D){const ok=d.v.filter(v=>v!=null);let lo=Math.min(...ok),hi=Math.max(...ok);const pad=(hi-lo)*.08||Math.abs(hi)*.05||1;lo=lo>=0?Math.max(0,lo-pad):lo-pad;hi=d.u=='%'?Math.min(Math.max(100,hi),hi+pad):hi+pad;
            const y=v=>T+(H-T-B)*(1-(v-lo)/(hi-lo)),s=document.createElement('section'),h=document.createElement('h2'),r=document.createElement('span');h.append(d.t,r);s.append(h);main.append(s);
            const g=document.createElementNS('http://www.w3.org/2000/svg','svg');g.setAttribute('viewBox',`0 0 ${W} ${H}`);g.setAttribute('role','img');g.setAttribute('aria-label',d.t);s.append(g);
            for(let k=0;k<4;k++){const v=lo+(hi-lo)*k/3;el(g,'line',{x1:L,x2:W-R,y1:y(v),y2:y(v),stroke:'var(--grid)'});el(g,'text',{x:L-6,y:y(v)+4,'text-anchor':'end'},fmt(v,d.u))}
            for(let k=0;k<=4;k++){const i=Math.round((N-1)*k/4);el(g,'text',{x:x(i),y:H-6,'text-anchor':k==0?'start':k==4?'end':'middle'},(k==0?'year ':'')+(i+1))}
            for(const m of E)if(m[1]&&m[0]/12<N)el(g,'line',{x1:x(m[0]/12),x2:x(m[0]/12),y1:T,y2:H-B,stroke:'var(--mute)','stroke-dasharray':'2 3'});
            let p='',pen=false;d.v.forEach((v,i)=>{if(v==null){pen=false;return}p+=(pen?'L':'M')+x(i).toFixed(1)+' '+y(v).toFixed(1);pen=true});
            el(g,'path',{d:p,fill:'none',stroke:'var(--s1)','stroke-width':1.5,'stroke-linejoin':'round'});const c=el(g,'line',{y1:T,y2:H-B,stroke:'var(--mute)',visibility:'hidden'});
            hov.push(i=>{c.setAttribute('visibility',i<0?'hidden':'visible');if(i>=0){c.setAttribute('x1',x(i));c.setAttribute('x2',x(i))}r.textContent=i<0?'':'year '+(i+1)+': '+fmt(d.v[i],d.u)});
            g.onpointermove=e=>{const b=g.getBoundingClientRect(),i=Math.round(((e.clientX-b.left)/b.width*W-L)/(W-L-R)*(N-1));hov.forEach(f=>f(Math.max(0,Math.min(N-1,i))))};g.onpointerleave=()=>hov.forEach(f=>f(-1))}
            if(E.length){const w=document.querySelector('#ev');for(const[head,only,open]of[['Alarms (dashed lines in the charts)',1,1],['Everything that happened',0,0]]){const d=document.createElement('details'),s=document.createElement('summary'),l=document.createElement('div');d.open=!!open;
            const rows=E.filter(m=>!only||m[1]);s.textContent=head+': '+rows.length;l.className='t';for(const m of rows){const q=document.createElement('div');q.textContent='year '+(Math.floor(m[0]/12)+1)+', month '+(m[0]%12+1)+': '+m[2];if(m[1])q.style.fontWeight=600;l.append(q)}d.append(s,l);w.append(d)}}
            const t=document.createElement('table'),hr=t.insertRow();for(const n of ['Year',...D.map(d=>d.t)]){const e=document.createElement('th');e.textContent=n;hr.append(e)}
            for(let i=0;i<N;i++){const q=t.insertRow();q.insertCell().textContent=i+1;for(const d of D)q.insertCell().textContent=fmt(d.v[i],d.u)}document.querySelector('div.t').append(t);
            </script></body></html>
            """;
}
