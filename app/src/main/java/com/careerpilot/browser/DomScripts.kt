package com.careerpilot.browser

/**
 * All injected scripts return a single JSON string. They never call native code,
 * so there is no JavaScript bridge to abuse: the app pulls results with
 * evaluateJavascript and treats them strictly as data.
 *
 * Arguments are injected through placeholders (__SEL__, __VAL__, ...) so no Kotlin
 * string interpolation can collide with JavaScript syntax.
 */
object DomScripts {

    private const val EXTRACT_JS = """(function(){
  function text(el){return (el.innerText||el.textContent||'').replace(/\s+/g,' ').trim();}
  var headings=[];
  document.querySelectorAll('h1,h2,h3').forEach(function(h,i){if(i<25){var t=text(h);if(t)headings.push(t);}});
  var links=[];
  document.querySelectorAll('a[href]').forEach(function(a,i){
    if(i<60){var t=text(a);if(t){links.push({text:t.slice(0,120),href:a.href});}}
  });
  var inputs=[];
  document.querySelectorAll('input,textarea,select').forEach(function(el,i){
    if(i<40){
      inputs.push({
        tag:el.tagName.toLowerCase(),
        type:(el.getAttribute('type')||'').toLowerCase(),
        name:el.getAttribute('name')||'',
        id:el.id||'',
        placeholder:el.getAttribute('placeholder')||'',
        label:(el.getAttribute('aria-label')||'').slice(0,80),
        selector: el.id ? ('#'+el.id) : (el.name ? (el.tagName.toLowerCase()+'[name="'+el.name+'"]') : '')
      });
    }
  });
  var mainEl=document.querySelector('main')||document.body;
  var bodyText=text(mainEl).slice(0,6000);
  return JSON.stringify({
    url:location.href,title:document.title,readyState:document.readyState,
    text:bodyText,headings:headings,links:links,inputs:inputs,
    formCount:document.forms.length
  });
})();"""

    const val PAGE_META = """(function(){
  return JSON.stringify({
    url:location.href,
    title:document.title,
    readyState:document.readyState,
    bodyChars:document.body?document.body.innerText.length:0
  });
})();"""

    private const val CLICK_JS = """(function(){
  try{
    var el=document.querySelector(__SEL__);
    if(!el)return JSON.stringify({ok:false,error:'element not found'});
    var r=el.getBoundingClientRect();
    if(r.width===0||r.height===0)return JSON.stringify({ok:false,error:'element not visible'});
    el.scrollIntoView({block:'center'});
    el.click();
    return JSON.stringify({ok:true,tag:el.tagName.toLowerCase(),text:(el.innerText||'').slice(0,120)});
  }catch(e){return JSON.stringify({ok:false,error:String(e)});}
})();"""

    private const val TYPE_JS = """(function(){
  try{
    var el=document.querySelector(__SEL__);
    if(!el)return JSON.stringify({ok:false,error:'field not found'});
    el.focus();
    var proto=el.tagName==='TEXTAREA'?window.HTMLTextAreaElement.prototype:window.HTMLInputElement.prototype;
    var setter=Object.getOwnPropertyDescriptor(proto,'value');
    if(setter&&setter.set){setter.set.call(el,__VAL__);}else{el.value=__VAL__;}
    el.dispatchEvent(new Event('input',{bubbles:true}));
    el.dispatchEvent(new Event('change',{bubbles:true}));
    return JSON.stringify({ok:true,chars:(el.value||'').length});
  }catch(e){return JSON.stringify({ok:false,error:String(e)});}
})();"""

    private const val SCROLL_JS = """(function(){
  var delta = __DELTA__;
  window.scrollBy({top:delta,behavior:'smooth'});
  return JSON.stringify({ok:true,y:Math.round(window.scrollY),height:Math.round(document.body.scrollHeight)});
})();"""

    private const val CLICK_TEXT_JS = """(function(){
  var needle=__TEXT__.toLowerCase();
  var candidates=Array.prototype.slice.call(document.querySelectorAll('button,a,[role=button],input[type=submit]'));
  for(var i=0;i<candidates.length;i++){
    var el=candidates[i];
    var label=((el.innerText||el.value||'')+'').toLowerCase();
    if(label.indexOf(needle)!==-1){
      el.scrollIntoView({block:'center'});el.click();
      return JSON.stringify({ok:true,text:label.slice(0,120)});
    }
  }
  return JSON.stringify({ok:false,error:'no matching button or link'});
})();"""

    val EXTRACT: String = EXTRACT_JS

    fun click(selector: String): String = CLICK_JS.replace("__SEL__", quote(selector))

    fun type(selector: String, value: String): String =
        TYPE_JS.replace("__SEL__", quote(selector)).replace("__VAL__", quote(value))

    fun fill(selector: String, value: String): String = type(selector, value)

    fun scroll(direction: String): String {
        val delta = if (direction.equals("up", ignoreCase = true)) "-Math.round(window.innerHeight*0.85)" else "Math.round(window.innerHeight*0.85)"
        return SCROLL_JS.replace("__DELTA__", delta)
    }

    fun clickByText(text: String): String = CLICK_TEXT_JS.replace("__TEXT__", quote(text))

    /** Minimal, safe JavaScript string literal encoding for injected arguments. */
    private fun quote(value: String): String = buildString {
        append('"')
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '/' -> append("/")
                else -> if (ch.code < 0x20) append(" ") else append(ch)
            }
        }
        append('"')
    }
}
