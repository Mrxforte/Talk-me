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
  // The original robot renders separate head, body, two arms and two legs.
  // Mirror its pivot hierarchy here: never animate the full actor as one photo.
  if (actor.style) actor.style.animation = 'none';
  var leftArm=null, upper=null, torso=null, legLeft=null, legRight=null;
  var hairBack=hair;
  var segment=wrapComments('Torso + raised arm','head','upperRig');
  if(segment){
    upper=segment;
    var children=Array.prototype.filter.call(segment.children,function(n){return n.nodeType===1;});
    if(children.length>=5){
      torso=document.createElementNS(NS,'g');torso.id='torsoRig';
      segment.insertBefore(torso,children[0]);
      [children[0],children[1],children[2]].forEach(function(n){torso.appendChild(n);});
      leftArm=document.createElementNS(NS,'g');leftArm.id='leftArmRig';
      segment.insertBefore(leftArm,children[3]);
      [children[3],children[4]].forEach(function(n){leftArm.appendChild(n);});
    }
  }
  if(legs){
    var legParts=Array.prototype.filter.call(legs.children,function(n){return n.nodeType===1;});
    if(legParts.length>=4){
      legLeft=document.createElementNS(NS,'g');legLeft.id='leftLegRig';
      legRight=document.createElementNS(NS,'g');legRight.id='rightLegRig';
      legs.insertBefore(legLeft,legParts[0]);
      legs.insertBefore(legRight,legParts[1]);
      [legParts[0],legParts[2]].forEach(function(n){legLeft.appendChild(n);});
      [legParts[1],legParts[3]].forEach(function(n){legRight.appendChild(n);});
      legs.style.animation='none';
    }
  }
  // Foxy has no human SVG comments: give the mascot its own physical limbs,
  // with the same robot-inspired shoulder and ankle pivots.
  if(!segment && /fox/i.test(svg.getAttribute('aria-label')||'')){
    var fox=Array.prototype.slice.call(actor.children);
    if(fox.length>=15) {
      var ns=NS;
      var legG=document.createElementNS(ns,'g');legG.id='legsRig';
      actor.insertBefore(legG,fox[0]);
      var ll=document.createElementNS(ns,'g');ll.id='leftLegRig';
      var rr=document.createElementNS(ns,'g');rr.id='rightLegRig';
      legG.appendChild(ll);legG.appendChild(rr);
      function fxpath(d,parent) {
        var x=document.createElementNS(ns,'path');
        x.setAttribute('d',d);x.setAttribute('fill','url(#cloth)');
        x.setAttribute('stroke','#41395C');x.setAttribute('stroke-width','4');
        parent.appendChild(x);
      }
      fxpath('M123 485 L131 612 L166 618 L180 485Z',ll);
      fxpath('M184 485 L196 618 L231 610 L235 477Z',rr);
      ll.appendChild(fox[1]);rr.appendChild(fox[2]);
      actor.removeChild(fox[0]);
      legs=legG;legLeft=ll;legRight=rr;
      var ug=document.createElementNS(ns,'g');ug.id='upperRig';
      actor.insertBefore(ug,fox[3]);ug.appendChild(fox[3]);
      var la=document.createElementNS(ns,'g');la.id='leftArmRig';
      var ra=document.createElementNS(ns,'g');ra.id='handRight';
      ug.appendChild(la);ug.appendChild(ra);
      function armPath(d,p){
        var x=document.createElementNS(ns,'path');
        x.setAttribute('d',d);x.setAttribute('fill','none');
        x.setAttribute('stroke','url(#cloth)');x.setAttribute('stroke-width','23');
        x.setAttribute('stroke-linecap','round');p.appendChild(x);
      }
      armPath('M128 330 Q85 377 113 460',la);
      armPath('M233 332 Q281 370 255 458',ra);
      actor.removeChild(fox[4]);
      var paw=document.createElementNS(ns,'path');
      paw.setAttribute('d','M106 455 L88 475');paw.setAttribute('stroke','#D7D4FF');
      paw.setAttribute('stroke-width','16');paw.setAttribute('stroke-linecap','round');la.appendChild(paw);
      var paw2=paw.cloneNode(true);paw2.setAttribute('d','M260 454 L277 475');ra.appendChild(paw2);
      actor.removeChild(fox[5]);
      var hg=document.createElementNS(ns,'g');hg.id='headRig';
      actor.insertBefore(hg,fox[6]);
      [fox[6],fox[7],fox[8],fox[9],fox[10],fox[11],fox[12],fox[13]].forEach(function(x){hg.appendChild(x);});
      leftArm=la;upper=ug;torso=ug;handRight=ra;head=hg;
      var tail=document.createElementNS(ns,'g');tail.id='tailRig';
      actor.insertBefore(tail,fox[15]);tail.appendChild(fox[15]);
      origin(tail,245,490);
    }
  }
  if(handRight)handRight.style.animation='none';
  if(eyes)eyes.style.animation='none';
  var eyeLids=document.getElementById('eyes');
  var job='teacher', age='adult', avatarId='emma';
  var robotMotion=null;
  function profile(id,ageGroup){
    avatarId=id||'emma';age=ageGroup||'adult';
    job=/coach|teen/.test(id)?'athlete':/doctor|scientist/.test(id)?'medical':
        /chef/.test(id)?'chef':/pilot|astronaut/.test(id)?'pilot':
        /grandma|grandpa|professor/.test(id)?'senior':
        /business/.test(id)?'business':/artist|music/.test(id)?'creative':
        /fox/.test(id)?'mascot':'teacher';
  }
  var face = head || actor;
  var eyes = document.getElementById('eyes');
  var handRight = document.getElementById('handRight');
  if(handRight)handRight.style.animation='none';
  if(eyes)eyes.style.animation='none';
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
  origin(actor,180,688);origin(legs,180,660);origin(hair,181,170);
  origin(upper,180,488);origin(torso,180,485);
  origin(leftArm,138,323);origin(legLeft,154,660);origin(legRight,209,660);
  origin(head,180,287);origin(eyes,180,210);origin(handRight,242,323);
  origin(brow,180,187);origin(fingers,273,364);origin(knees,180,567);
  var state = {
    phase:'idle', emotion:2, intensity:0.6, smile:0.2, browLift:0,
    browTilt:0, eyeOpen:1, headTilt:0, headYaw:0, leftArm:0,rightArm:0,
    kneeBend:0, fingerCurl:0, hairSway:0, viseme:'REST', voice:0,
    paused:false, manual:false
  };
  var current = {head:0, hair:0, arm:0, bend:0, eyebrows:0, eye:1, jaw:0};
  var idleActions = ['breathe','look','hair_fix','head_touch','stretch',
    'yoga_side','shoulder_roll','thoughtful','squat','balance','warmup','salute'];
  // 100 reproducible pose variants (10 gesture families x 10 distinct articulations).
  // These are procedural variations, not 100 motion-captured animations.
  var motionFamilies = ['breathe','look','hair_fix','head_touch','stretch',
    'yoga_side','shoulder_roll','thoughtful','balance','warmup'];
  var lastMotionIndex = -1, lastMotionSlot = null, cachedVariation = null;
  function motionVariant(slot) {
    var slotKey=avatarId+':'+slot;
    if (slotKey === lastMotionSlot) return cachedVariation;
    // Coprime stride visits all 100 variations without an immediate duplicate.
    var index = (slot * 37 + avatarId.length * 13) % 100;
    if (index === lastMotionIndex) index = (index + 1) % 100;
    lastMotionIndex = index;
    lastMotionSlot=slotKey;
    cachedVariation={
      index:index, family:motionFamilies[index % 10],
      amplitude:0.65 + (Math.floor(index / 10) % 5) * 0.11,
      side:(Math.floor(index / 10) % 2 ? 1 : -1),
      head:((index * 3) % 9 - 4) * 0.65,
      wrist:((index * 7) % 13 - 6) * 0.7,
      knee:((index * 11) % 7) * 0.004
    };
    return cachedVariation;
  }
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
  // Every movement uses its own pivot: shoulder, wrist, neck, waist, hip and ankle.
  // Boot positions stay floor-anchored, as in TutorCharacterView.
  function render(now) {
    requestAnimationFrame(render);
    if(state.paused || now-lastFrame<32)return;
    lastFrame=now;
    var t=(now-startTime)/1000, speaking=state.phase==='speaking',
        listening=state.phase==='listening', idle=state.phase==='idle';
    var intensity=clip(state.voice||0,0,1);
    var secSlot=Math.floor(t/5.4);
    var baseIndex=(secSlot*37+avatarId.length*11)%idleActions.length;
    var variation=motionVariant(secSlot);
    var action=variation.family;
    // Different personalities and ages get different idle action libraries.
    if(job==='senior'){
      action=['breathe','thoughtful','look','shoulder_roll','head_touch','balance'][secSlot%6];
    }else if(job==='athlete'){
      action=['warmup','squat','shoulder_roll','balance','stretch','yoga_side'][secSlot%6];
    }else if(job==='medical'){
      action=['thoughtful','look','stretch','head_touch','breathe','balance'][secSlot%6];
    }else if(job==='chef'){
      action=['look','thoughtful','wrist_stretch','stretch','breathe','hair_fix'][secSlot%6];
    }else if(job==='pilot'){
      action=['salute','look','breathe','shoulder_roll','balance','thoughtful'][secSlot%6];
    }else if(job==='business'){
      action=['thoughtful','look','head_touch','balance','breathe','stretch'][secSlot%6];
    }else if(job==='creative'){
      action=['hair_fix','look','thoughtful','stretch','breathe','wrist_stretch'][secSlot%6];
    }
    var slotTime=t%5.4, envelope=Math.pow(Math.sin(Math.PI*slotTime/5.4),2);
    var breathing=Math.sin(t*2.25)*1.2, nod=0, tilt=state.headTilt,
        leftDeg=state.leftArm,rightDeg=state.rightArm, bend=state.kneeBend,
        yaw=state.headYaw, hipShift=0, torsoLean=0, hairMove=0,
        shoulderL=0,shoulderR=0, eyeNarrow=0;
    var robot=robotMotion;
    var kneeLeft=0, kneeRight=0, ankleLeft=0, ankleRight=0;
    if(speaking){
      // Never lock both arms raised during speech: vary one-handed explanations,
      // gentle open-palm instruction and listening gestures.
      var beat=Math.floor(t/2.8)%4;
      leftDeg=(beat===1?-17:beat===3?14:2)+Math.sin(t*3.5)*4;
      rightDeg=(beat===0?-42:beat===2?-19:7)+Math.sin(t*5.1)*8*intensity;
      nod=Math.sin(t*3.4)*(2+intensity*3);
      tilt+=Math.sin(t*1.9)*2;
      torsoLean=Math.sin(t*1.7)*(1.4+intensity);
    } else if(listening){
      leftDeg=3;rightDeg=-6;nod=Math.sin(t*1.8)*2.1;
      tilt+=Math.sin(t*.8)*2;
    } else if(idle){
      // Reuse robot-specific idle sample when it is available from native Kotlin.
      if(robot&&job==='athlete'){
        bend=robot.squatCompress*.95;
        torsoLean=robot.torsoTilt;
        hipShift=robot.pelvisShift*360;
        leftDeg=robot.leftSwing+(robot.leftRaise>0.5?-33:0);
        rightDeg=robot.rightSwing+(robot.rightRaise>0.5?-37:0);
        tilt+=robot.headRoll;
        yaw=robot.headYaw;
        shoulderL=robot.leftShoulder*780;
        shoulderR=robot.rightShoulder*780;
        eyeNarrow=robot.eyeSquint;
      } else {
        switch(action){
          case 'hair_fix':
            rightDeg=-125*envelope;leftDeg=0;tilt-=5*envelope;
            hairMove=3*envelope;break;
          case 'head_touch':
            rightDeg=-118*envelope;tilt=7*envelope;break;
          case 'stretch':
            leftDeg=24*envelope;rightDeg=-26*envelope;
            torsoLean=4*envelope;break;
          case 'yoga_side':
            leftDeg=-26*envelope;rightDeg=25*envelope;
            torsoLean=8*envelope;tilt=-10*envelope;bend=.045*envelope;break;
          case 'shoulder_roll':
            shoulderL=Math.sin(t*2.6)*3.5*envelope;
            shoulderR=Math.cos(t*2.6)*3.5*envelope;
            leftDeg=Math.sin(t*2.6)*9*envelope;break;
          case 'thoughtful':
            rightDeg=-93*envelope;tilt=-9*envelope;eyeNarrow=.15*envelope;break;
          case 'squat':
            bend=.06*Math.pow(Math.sin(slotTime*1.4),2)*envelope;
            leftDeg=12*envelope;rightDeg=-13*envelope;break;
          case 'balance':
            bend=.022*envelope;hipShift=4*envelope;
            torsoLean=3.5*envelope;break;
          case 'warmup':
            bend=.02*envelope;leftDeg=Math.sin(slotTime*3)*18*envelope;
            rightDeg=-leftDeg;break;
          case 'salute':
            rightDeg=-107*envelope;tilt=-3*envelope;break;
          case 'look':
            yaw=Math.sin(slotTime*.7)*8*envelope;tilt=2*envelope;break;
          default:
            leftDeg=1.5*Math.sin(t*.7);
            rightDeg=-1.7*Math.sin(t*.8);
        }
      }
    }
    // Independent knee and ankle motion, with softer amplitudes for older tutors.
    // Dynamic excursions return to zero before the next gesture.
    if (idle) {
      var amplitude=variation.amplitude*envelope;
      var legShift=Math.sin(slotTime*1.15)*amplitude;
      kneeLeft=clip(bend + variation.knee*amplitude +
        (variation.side>0 ? .016 : .006)*Math.max(0,legShift),0,.13);
      kneeRight=clip(bend + variation.knee*amplitude +
        (variation.side<0 ? .016 : .006)*Math.max(0,-legShift),0,.13);
      ankleLeft=variation.side>0 ? 1.8*amplitude : -.7*amplitude;
      ankleRight=variation.side<0 ? -1.8*amplitude : .7*amplitude;
      // Micro-gestures stop the repeated raised-arm silhouette.
      leftDeg+=variation.wrist*.3*amplitude;
      rightDeg-=variation.wrist*.28*amplitude;
      tilt+=variation.head*amplitude;
    } else if (speaking) {
      kneeLeft=.008*Math.max(0,Math.sin(t*.8));
      kneeRight=.008*Math.max(0,Math.cos(t*.75));
    }
    // Shared native robot motions drive the subtle base posture for EVERY tutor.
    // Profession/age-specific gestures are added on top, rather than replacing
    // the actual robot's breathing, head, shoulder and foot-anchored posture.
    if(robot && job!=='athlete') {
      torsoLean+=robot.torsoTilt*.18;
      tilt+=robot.headRoll*.12;
      leftDeg+=robot.leftSwing*.15;
      rightDeg+=robot.rightSwing*.15;
      bend+=robot.squatCompress*(job==='senior'?.18:.32);
    }
    // Older tutors use smaller, slower joint amplitudes; children are more lively.
    var ageFactor=job==='senior'?.52:job==='athlete'?1.12:1;
    leftDeg*=ageFactor;rightDeg*=ageFactor;torsoLean*=ageFactor;
    current.head=ease(current.head,tilt+nod,.14);
    current.arm=ease(current.arm,rightDeg,.13);
    current.left=ease(current.left||0,leftDeg,.13);
    current.hair=ease(current.hair,Math.sin(t*2.3)*(.7+state.hairSway)+hairMove,.13);
    current.bend=ease(current.bend,bend,.10);
    var legFactor=job==='senior'?.45:job==='athlete'?1.1:1;
    current.kneeLeft=ease(current.kneeLeft||0,kneeLeft*legFactor,.10);
    current.kneeRight=ease(current.kneeRight||0,kneeRight*legFactor,.10);
    current.ankleLeft=ease(current.ankleLeft||0,ankleLeft*legFactor,.10);
    current.ankleRight=ease(current.ankleRight||0,ankleRight*legFactor,.10);
    current.upper=ease(current.upper||0,torsoLean,.10);
    current.shift=ease(current.shift||0,hipShift,.09);
    current.yaw=ease(current.yaw||0,yaw,.10);
    current.eyebrows=ease(current.eyebrows,state.browLift,.15);
    current.eye=ease(current.eye,state.eyeOpen,.11);
    // Critical: actor and native room remain absolutely STATIC.
    actor.style.transform='none';
    if(upper)upper.style.transform='translate('+current.shift+'px,'+
      (breathing*.7+current.bend*32)+'px) rotate('+current.upper+'deg)';
    if(head)head.style.transform='rotate('+(current.head+current.upper*.55)+'deg) translateX('+(current.yaw*.14)+'px)';
    if(hairBack)hairBack.style.transform='rotate('+(current.head*.55+current.hair)+'deg)';
    if(leftArm)leftArm.style.transform='translateY('+shoulderL+'px) rotate('+current.left+'deg)';
    if(handRight)handRight.style.transform='translateY('+shoulderR+'px) rotate('+current.arm+'deg)';
    // Rotate legs around each FOOT, not around the body; feet stay on floor.
    var leftKnee=clip(current.bend+current.kneeLeft,0,.18);
    var rightKnee=clip(current.bend+current.kneeRight,0,.18);
    if(legLeft)legLeft.style.transform='rotate('+(-leftKnee*90+current.ankleLeft)+'deg) scaleY('+(1-leftKnee)+')';
    if(legRight)legRight.style.transform='rotate('+(rightKnee*90+current.ankleRight)+'deg) scaleY('+(1-rightKnee)+')';
    if(fingers)fingers.style.transform='rotate('+((state.fingerCurl*.5+Math.sin(t*4)*.03)*12)+'deg)';
    if(brow)brow.style.transform='translateY('+(-current.eyebrows*6)+'px) rotate('+(state.browTilt*4)+'deg)';
    if(eyes){
      var blink=(Math.sin(t*.86+avatarId.length)>.989)?.09:1;
      eyes.style.transform='scaleY('+(clip(current.eye*(1-eyeNarrow),.36,1.24)*blink)+')';
    }
    if(mouth){
      if(speaking){
        var shape=mouthShape(state.viseme);
        var pulse=.82+.2*Math.sin(t*13);
        lips.setAttribute('rx',String(shape[0]));
        lips.setAttribute('ry',String(Math.max(1.5,shape[1]*pulse)));
        lips.setAttribute('opacity','1');
        tongue.setAttribute('opacity',shape[1]>5?'.68':'0');
      }else{lips.setAttribute('opacity','0');tongue.setAttribute('opacity','0');}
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
    setProfile: function(id,ageGroup){profile(id,ageGroup);},
    setRobotMotion: function(sample){robotMotion=sample;},
    debugState: function(){return {emotion:state.emotion,phase:state.phase,viseme:state.viseme,motionVariants:100,profile:avatarId};}
  };
  requestAnimationFrame(render);
})();