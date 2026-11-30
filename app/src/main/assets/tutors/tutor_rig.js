/* TalkMe 2.5D skeletal-style SVG controller. Offline, no network, no dependencies. */
(function () {
  'use strict';
  var svg = document.documentElement;
  if (!svg || svg.localName !== 'svg') return;
  var actor = document.getElementById('actor');
  if (!actor || window.talkmeRig) return;
  var NS = 'http://www.w3.org/2000/svg';
  // Layer 1 is a separate native Android View. The SVG contains only Layer 2.
  Array.prototype.forEach.call(svg.children, function (node) {
    if (node !== actor && node.tagName.toLowerCase() !== 'defs' &&
        node.tagName.toLowerCase() !== 'style') node.style.display = 'none';
  });
  svg.style.background = 'transparent';
  svg.style.overflow = 'hidden';

  function make(tag, attrs, parent) {
    var elem = document.createElementNS(NS, tag);
    for (var k in attrs) if (Object.prototype.hasOwnProperty.call(attrs, k))
      elem.setAttribute(k, String(attrs[k]));
    (parent || actor).appendChild(elem);
    return elem;
  }
  function wrapComments(startComment, endComment, id) {
    var nodes = Array.prototype.slice.call(actor.childNodes);
    var start = -1, end = nodes.length;
    nodes.forEach(function (n, index) {
      if (n.nodeType === 8 && n.nodeValue.indexOf(startComment) >= 0) start = index;
      if (n.nodeType === 8 && n.nodeValue.indexOf(endComment) >= 0 && start !== -1 && index > start && end === nodes.length) end = index;
    });
    if (start < 0 || end <= start + 1) return null;
    var chosen = nodes.slice(start + 1, end);
    var group = document.createElementNS(NS, 'g');
    group.id = id;
    actor.insertBefore(group, chosen[0]);
    chosen.forEach(function (n) { group.appendChild(n); });
    return group;
  }
  var legs = wrapComments('Legs and shoes', 'Hair back', 'legsRig');
  var hair = wrapComments('Hair back', 'Neck', 'hairRig');
  var head = null;
  (function () {
    var nodes = Array.prototype.slice.call(actor.childNodes);
    var start = -1, end = nodes.length;
    nodes.forEach(function (n, i) {
      if (n.nodeType === 8 && n.nodeValue.indexOf('head') >= 0) start = i;
      if (start >= 0 && i > start && n.nodeType === 1 && n.tagName.toLowerCase() === 'rect' &&
          n.getAttribute('x') === '154' && end === nodes.length) end = i;
    });
    if (start < 0) return;
    var picked = nodes.slice(start + 1, end).filter(function(n){return n.nodeType===1;});
    if (!picked.length) return;
    head = document.createElementNS(NS, 'g');head.id='headRig';
    actor.insertBefore(head, picked[0]);
    picked.forEach(function(n){head.appendChild(n);});
  })();
  var face = head || actor;
  var eyes = document.getElementById('eyes');
  var handRight = document.getElementById('handRight');
  var brow = make('g', {'id':'browRig'}, face);
  make('path', {'d':'M133 184 Q151 175 169 185', 'stroke':'#483045',
    'stroke-width':'4', 'fill':'none', 'stroke-linecap':'round'}, brow);
  make('path', {'d':'M190 185 Q208 176 225 184', 'stroke':'#483045',
    'stroke-width':'4', 'fill':'none', 'stroke-linecap':'round'}, brow);
  var mouth = make('g', {'id':'lipRig'}, face);
  var lips = make('ellipse', {'id':'mouthSpeech','cx':'180','cy':'254','rx':'13',
    'ry':'2','fill':'#61334A','stroke':'#B8677D','stroke-width':'1.6','opacity':'0'}, mouth);
  var tongue = make('ellipse', {'cx':'180','cy':'257','rx':'7','ry':'2','fill':'#E9A0A9','opacity':'0'}, mouth);
  var fingers = make('g', {'id':'fingerRig'}, actor);
  make('path', {'d':'M281 364 l5 -10 M278 369 l9 -5 M132 450 l-8 -9 M135 454 l-5 -10',
    'stroke':'#D7978B','stroke-width':'2.5','stroke-linecap':'round','fill':'none'}, fingers);
  var knees = make('g', {'id':'kneeDetails'}, actor);
  make('path', {'d':'M148 563 q17 9 32 0 M189 563 q17 9 33 0',
    'stroke':'#C9B6E6','stroke-width':'2','opacity':'.35','fill':'none'}, knees);

  function origin(el,x,y) {
    if (!el) return;
    el.style.transformBox = 'view-box';
    el.style.transformOrigin = x + 'px ' + y + 'px';
  }
  origin(actor,180,688);origin(legs,180,505);origin(hair,181,164);
  origin(head,180,213);origin(eyes,180,210);origin(handRight,242,325);
  origin(brow,180,187);origin(fingers,273,364);origin(knees,180,567);
  var state = {
    phase:'idle', emotion:2, intensity:0.6, smile:0.2, browLift:0,
    browTilt:0, eyeOpen:1, headTilt:0, headYaw:0, leftArm:0,rightArm:0,
    kneeBend:0, fingerCurl:0, hairSway:0, viseme:'REST', voice:0,
    paused:false, manual:false
  };
  var current = {head:0, hair:0, arm:0, bend:0, eyebrows:0, eye:1, jaw:0};
  var idleActions = ['breathe','look','hair_fix','head_touch','stretch',
    'yoga_side','shoulder_roll','wave','wrist_stretch','thoughtful'];
  var startTime = performance.now(), lastFrame=0;
  function ease(a,b,k){return a+(b-a)*k;}
  function clip(v,lo,hi){return Math.max(lo,Math.min(hi,v));}
  function mouthShape(type) {
    switch(type) {
      case 'A': return [14,9]; case 'E': return [16,5]; case 'I': return [16,3];
      case 'O': return [8,10]; case 'U': return [6,8]; case 'F_V': return [15,2];
      case 'M_B_P': return [13,1.2]; case 'L':return [12,6];
      case 'S_Z':return [14,3]; case 'TH':return [12,6];
      case 'W_R': return [8,5]; default: return [13,5];
    }
  }
  function render(now) {
    requestAnimationFrame(render);
    if(state.paused || now - lastFrame < 32) return;
    lastFrame=now;
    var t=(now-startTime)/1000, speaking=state.phase==='speaking',
        listening=state.phase==='listening', idle=state.phase==='idle';
    var action = idle ? idleActions[Math.floor(t/11)%idleActions.length] : 'active';
    var step=t%11;
    // Only Layer 2 moves. The room and Android-native microphone stay fixed.
    var breathe=Math.sin(t*2.2)*1.5;
    var nod=speaking?Math.sin(t*5.2)*2.4:(listening?Math.sin(t*2)*1.5:0);
    var tilt=state.headTilt+nod;
    var arm=state.rightArm + (speaking?Math.sin(t*6.4)*12:0);
    var bend=state.kneeBend;
    var hairMove=Math.sin(t*2.7)*(.45+state.hairSway*2);
    var finger=state.fingerCurl;
    if(idle) {
      switch(action) {
        case 'hair_fix':
          arm = -48 - 8*Math.sin(step*1.4);
          tilt=-6;hairMove += Math.sin(t*3)*4;finger=.55;break;
        case 'head_touch': arm=-62;tilt=8;finger=.75;break;
        case 'stretch': arm=-26;tilt=-8;bend=.06;break;
        case 'yoga_side':arm=28;tilt=15*Math.sin(clip(step/4,0,1)*Math.PI);bend=.10;break;
        case 'shoulder_roll':arm=Math.sin(step*2)*16;tilt=2;break;
        case 'wave':arm=-23+20*Math.sin(step*3.2);break;
        case 'wrist_stretch':finger=.9;arm=15;break;
        case 'thoughtful':arm=-28;tilt=-10;break;
        case 'look':tilt=Math.sin(step*.75)*9;break;
      }
    }
    current.head=ease(current.head,tilt,.12);
    current.arm=ease(current.arm,arm,.11);
    current.hair=ease(current.hair,hairMove,.14);
    current.bend=ease(current.bend,bend,.09);
    current.eyebrows=ease(current.eyebrows,state.browLift,.15);
    current.eye=ease(current.eye,state.eyeOpen,.13);
    var jump=(speaking?Math.sin(t*5)*.5:0);
    actor.style.transform='translate(0px,'+(breathe+jump+current.bend*20)+'px)';
    if(head) head.style.transform='rotate('+current.head+'deg) translateX('+(state.headYaw*0.16)+'px)';
    if(hair) hair.style.transform='rotate('+current.hair+'deg)';
    if(handRight) handRight.style.transform='translate('+(current.arm< -30?-19:0)+'px,'+
      (current.arm< -30?-80:0)+'px) rotate('+current.arm+'deg)';
    if(fingers) fingers.style.transform='rotate('+(finger*11)+'deg)';
    if(legs) legs.style.transform='scaleY('+(1-current.bend*.15)+')';
    if(knees) knees.style.transform='translateY('+(current.bend*13)+'px)';
    if(brow) brow.style.transform='translateY('+(-current.eyebrows*6)+'px) rotate('+(state.browTilt*4)+'deg)';
    if(eyes) {
      var blink=(Math.sin(t*1.03)>0.988)?0.18:1;
      eyes.style.transform='scaleY('+(clip(current.eye,0.42,1.22)*blink)+')';
    }
    if(mouth) {
      if(speaking) {
        var shape=mouthShape(state.viseme);
        var breath=0.76+0.3*Math.sin(t*14);
        lips.setAttribute('rx',String(shape[0]));
        lips.setAttribute('ry',String(Math.max(1.2,shape[1]*breath)));
        lips.setAttribute('opacity','1');
        tongue.setAttribute('opacity',shape[1]>5?'.73':'0');
      } else {lips.setAttribute('opacity','0');tongue.setAttribute('opacity','0');}
    }
  }
  window.talkmeRig = {
    setState: function(next) {
      if(!next || typeof next!=='object')return;
      Object.keys(state).forEach(function(k){
        if(Object.prototype.hasOwnProperty.call(next,k) &&
           (typeof next[k]==='number' || typeof next[k]==='string' || typeof next[k]==='boolean'))
          state[k]=next[k];
      });
    },
    pause: function(flag){state.paused=!!flag;},
    debugState: function(){return {emotion:state.emotion,phase:state.phase,viseme:state.viseme};}
  };
  requestAnimationFrame(render);
})();