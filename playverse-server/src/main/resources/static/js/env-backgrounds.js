// Realistic, muted, softly-blurred environmental backgrounds per desk scenario.
const ENV_SCENES = {
  // 1. SCHOOL BENCH: Realistic school classroom
  bench: () => `
    <svg viewBox="0 0 1280 720" preserveAspectRatio="xMidYMid slice" xmlns="http://www.w3.org/2000/svg">
      <!-- Classroom walls & floor -->
      <rect width="1280" height="720" fill="#B8B2A2"/>
      <rect y="480" width="1280" height="240" fill="#8C7E6A"/>
      <rect x="0" y="0" width="180" height="720" fill="#A6A091"/>

      <!-- Left classroom windows with soft natural daylight -->
      <rect x="28" y="70" width="110" height="260" fill="#D8E0E4"/>
      <rect x="34" y="76" width="98" height="120" fill="#E6ECEF"/>
      <rect x="34" y="204" width="98" height="120" fill="#DCE4E8"/>
      <polygon points="138,70 420,260 420,560 138,330" fill="#ECEBE2" opacity="0.18"/>

      <!-- Green blackboard at front -->
      <rect x="330" y="95" width="620" height="205" rx="6" fill="#5D4B38"/>
      <rect x="344" y="109" width="592" height="177" fill="#2B4236"/>
      <line x1="380" y1="155" x2="540" y2="155" stroke="#CBD5CC" stroke-width="4" opacity="0.35"/>
      <line x1="380" y1="185" x2="490" y2="185" stroke="#CBD5CC" stroke-width="3" opacity="0.28"/>

      <!-- Wall clock above blackboard -->
      <circle cx="640" cy="52" r="24" fill="#E5E1D6" stroke="#6E6659" stroke-width="4"/>
      <line x1="640" y1="52" x2="640" y2="38" stroke="#47423B" stroke-width="3"/>
      <line x1="640" y1="52" x2="651" y2="56" stroke="#47423B" stroke-width="2.5"/>

      <!-- Distant teacher silhouette near blackboard -->
      <circle cx="845" cy="215" r="22" fill="#5C5349"/>
      <path d="M812 245 Q845 235 878 245 L886 385 L804 385 Z" fill="#4E555E"/>

      <!-- Distant classroom benches, students & school bags -->
      <g opacity="0.88">
        <!-- Back row -->
        <rect x="260" y="370" width="210" height="22" fill="#8B6F4E"/>
        <rect x="535" y="370" width="210" height="22" fill="#8B6F4E"/>
        <rect x="810" y="370" width="210" height="22" fill="#8B6F4E"/>
        <!-- Students in back row -->
        <circle cx="320" cy="330" r="20" fill="#4A443E"/>
        <path d="M294 352 Q320 344 346 352 L352 405 L288 405 Z" fill="#5A6978"/>
        <circle cx="415" cy="332" r="19" fill="#3D3732"/>
        <path d="M390 354 Q415 346 440 354 L444 405 L386 405 Z" fill="#736358"/>

        <circle cx="595" cy="328" r="20" fill="#443D37"/>
        <path d="M568 350 Q595 342 622 350 L628 405 L562 405 Z" fill="#687568"/>
        <circle cx="690" cy="334" r="19" fill="#524840"/>
        <path d="M665 355 Q690 347 715 355 L720 405 L660 405 Z" fill="#5D6270"/>

        <circle cx="885" cy="330" r="20" fill="#3E3833"/>
        <path d="M858 352 Q885 344 912 352 L918 405 L852 405 Z" fill="#6E5D53"/>

        <!-- Front-ish benches & school bags -->
        <rect x="210" y="455" width="250" height="28" fill="#7D6242"/>
        <rect x="780" y="455" width="250" height="28" fill="#7D6242"/>
        <rect x="195" y="478" width="42" height="52" rx="8" fill="#4D5B66"/>
        <rect x="1015" y="476" width="44" height="54" rx="8" fill="#6B534B"/>
      </g>
    </svg>
  `,

  // 2. OFFICE DESK: Realistic modern office environment
  office: () => `
    <svg viewBox="0 0 1280 720" preserveAspectRatio="xMidYMid slice" xmlns="http://www.w3.org/2000/svg">
      <!-- Modern office walls & muted carpet -->
      <rect width="1280" height="720" fill="#AEB4BC"/>
      <rect y="470" width="1280" height="250" fill="#6D727B"/>

      <!-- Tall office windows with soft daylight -->
      <rect x="40" y="45" width="380" height="310" fill="#DCE4EA"/>
      <line x1="166" y1="45" x2="166" y2="355" stroke="#8C949E" stroke-width="6"/>
      <line x1="293" y1="45" x2="293" y2="355" stroke="#8C949E" stroke-width="6"/>

      <!-- Glass partition & meeting room -->
      <rect x="470" y="65" width="460" height="320" fill="#BFC7CE" opacity="0.72"/>
      <rect x="470" y="65" width="460" height="320" fill="none" stroke="#7E858E" stroke-width="6"/>
      <line x1="700" y1="65" x2="700" y2="385" stroke="#7E858E" stroke-width="5"/>
      <!-- Meeting table inside glass room -->
      <rect x="560" y="295" width="280" height="22" fill="#8C7E70"/>

      <!-- Filing cabinets on right -->
      <rect x="1020" y="190" width="170" height="280" fill="#8D939B"/>
      <line x1="1020" y1="260" x2="1190" y2="260" stroke="#737982" stroke-width="4"/>
      <line x1="1020" y1="330" x2="1190" y2="330" stroke="#737982" stroke-width="4"/>
      <line x1="1020" y1="400" x2="1190" y2="400" stroke="#737982" stroke-width="4"/>

      <!-- Distant coworkers at computer desks & office chairs -->
      <g opacity="0.88">
        <!-- Desk 1 & monitor -->
        <rect x="150" y="380" width="260" height="18" fill="#9A8F82"/>
        <rect x="230" y="318" width="76" height="48" rx="3" fill="#4B525C"/>
        <rect x="262" y="366" width="12" height="14" fill="#5D646E"/>
        <!-- Coworker 1 -->
        <circle cx="210" cy="312" r="20" fill="#4A4540"/>
        <path d="M180 335 Q210 326 240 335 L246 410 L174 410 Z" fill="#485463"/>
        <rect x="184" y="388" width="54" height="58" rx="8" fill="#3D424A"/>

        <!-- Desk 2 & monitor -->
        <rect x="520" y="395" width="260" height="18" fill="#9A8F82"/>
        <rect x="615" y="332" width="78" height="50" rx="3" fill="#4B525C"/>
        <circle cx="575" cy="325" r="20" fill="#564E46"/>
        <path d="M545 348 Q575 339 605 348 L612 420 L538 420 Z" fill="#5D6770"/>
        <rect x="548" y="400" width="54" height="60" rx="8" fill="#3D424A"/>

        <!-- Desk 3 & coworker -->
        <rect x="860" y="405" width="230" height="18" fill="#9A8F82"/>
        <rect x="935" y="344" width="72" height="46" rx="3" fill="#4B525C"/>
        <circle cx="910" cy="340" r="19" fill="#423C37"/>
        <path d="M882 362 Q910 354 938 362 L944 428 L876 428 Z" fill="#5C5852"/>
      </g>
    </svg>
  `,

  // 3. ROUND TABLE: Cozy shared library or common-room environment
  round: () => `
    <svg viewBox="0 0 1280 720" preserveAspectRatio="xMidYMid slice" xmlns="http://www.w3.org/2000/svg">
      <!-- Warm muted library walls & wood floor -->
      <rect width="1280" height="720" fill="#8C7E6E"/>
      <rect y="485" width="1280" height="235" fill="#635343"/>

      <!-- Warm indoor overhead lighting -->
      <ellipse cx="420" cy="90" rx="180" ry="70" fill="#E8D2A6" opacity="0.22"/>
      <ellipse cx="880" cy="90" rx="180" ry="70" fill="#E8D2A6" opacity="0.22"/>

      <!-- Tall wooden bookshelves -->
      <rect x="55" y="75" width="290" height="390" fill="#5A4534"/>
      <rect x="935" y="75" width="290" height="390" fill="#5A4534"/>
      <!-- Shelf planks & muted books -->
      <g fill="#745C46">
        <rect x="65" y="155" width="270" height="10"/><rect x="65" y="245" width="270" height="10"/>
        <rect x="65" y="335" width="270" height="10"/><rect x="65" y="425" width="270" height="10"/>
        <rect x="945" y="155" width="270" height="10"/><rect x="945" y="245" width="270" height="10"/>
        <rect x="945" y="335" width="270" height="10"/><rect x="945" y="425" width="270" height="10"/>
      </g>
      <g opacity="0.75">
        <rect x="78" y="102" width="18" height="53" fill="#6E5A4F"/><rect x="99" y="110" width="16" height="45" fill="#56635A"/>
        <rect x="118" y="105" width="20" height="50" fill="#7D6B52"/><rect x="142" y="112" width="15" height="43" fill="#5C6270"/>
        <rect x="960" y="104" width="18" height="51" fill="#6E5A4F"/><rect x="982" y="112" width="16" height="43" fill="#56635A"/>
        <rect x="1002" y="106" width="20" height="49" fill="#7D6B52"/>
      </g>

      <!-- Framed wall decorations in center -->
      <rect x="490" y="110" width="120" height="90" fill="#A89A88" stroke="#5A4534" stroke-width="6"/>
      <rect x="670" y="110" width="120" height="90" fill="#9E9282" stroke="#5A4534" stroke-width="6"/>

      <!-- Distant people studying & chatting at common-room tables -->
      <g opacity="0.88">
        <rect x="410" y="390" width="210" height="18" fill="#785E44"/>
        <circle cx="465" cy="335" r="20" fill="#463E38"/>
        <path d="M438 358 Q465 349 492 358 L498 415 L432 415 Z" fill="#59635E"/>
        <circle cx="565" cy="338" r="19" fill="#524840"/>
        <path d="M540 360 Q565 351 590 360 L595 415 L535 415 Z" fill="#6E5D52"/>

        <rect x="690" y="405" width="190" height="18" fill="#785E44"/>
        <circle cx="785" cy="348" r="20" fill="#3E3732"/>
        <path d="M758 370 Q785 362 812 370 L818 430 L752 430 Z" fill="#585E6B"/>
      </g>
    </svg>
  `,

  // 4. DONUT TABLE: Minimalist architectural atrium / modern lounge
  donut: () => `
    <svg viewBox="0 0 1280 720" preserveAspectRatio="xMidYMid slice" xmlns="http://www.w3.org/2000/svg">
      <!-- Architectural concrete/stone walls & muted stone floor -->
      <rect width="1280" height="720" fill="#9A9EA4"/>
      <rect y="485" width="1280" height="235" fill="#6E7278"/>

      <!-- Soft skylight daylight -->
      <rect x="340" y="0" width="600" height="120" fill="#DCE2E8" opacity="0.45"/>

      <!-- Architectural columns -->
      <rect x="140" y="0" width="90" height="485" fill="#84888E"/>
      <rect x="1050" y="0" width="90" height="485" fill="#84888E"/>

      <!-- Recessed warm ceiling lights -->
      <ellipse cx="440" cy="48" rx="35" ry="12" fill="#E8DFCA" opacity="0.5"/>
      <ellipse cx="840" cy="48" rx="35" ry="12" fill="#E8DFCA" opacity="0.5"/>

      <!-- Indoor potted plants -->
      <rect x="275" y="410" width="46" height="75" fill="#6B6862"/>
      <ellipse cx="298" cy="375" rx="44" ry="48" fill="#5A6958"/>
      <rect x="960" y="410" width="46" height="75" fill="#6B6862"/>
      <ellipse cx="983" cy="375" rx="44" ry="48" fill="#5A6958"/>

      <!-- Distant lounge seating & cafe tables -->
      <g opacity="0.86">
        <rect x="450" y="400" width="150" height="16" fill="#7D8085"/>
        <rect x="465" y="416" width="14" height="65" fill="#585B60"/>
        <rect x="570" y="416" width="14" height="65" fill="#585B60"/>
        <circle cx="520" cy="348" r="19" fill="#464544"/>
        <path d="M494 370 Q520 362 546 370 L552 430 L488 430 Z" fill="#5A6068"/>

        <rect x="700" y="408" width="140" height="16" fill="#7D8085"/>
        <circle cx="775" cy="356" r="19" fill="#524D48"/>
        <path d="M748 378 Q775 370 802 378 L808 436 L742 436 Z" fill="#64625E"/>
      </g>
    </svg>
  `
};

export function applyGameEnvironment(deskStyle) {
  const style = ENV_SCENES[deskStyle] ? deskStyle : 'office';
  const vg = document.getElementById('view-game');
  const bg = document.getElementById('gameEnvBg');
  if (vg) vg.dataset.desk = style;
  if (bg) bg.innerHTML = ENV_SCENES[style]();
}
