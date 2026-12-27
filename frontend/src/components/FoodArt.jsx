/** Drawings of each restaurant's signature dish, seen from above. */
const DISHES = {
  curry: (
    <>
      <circle cx="100" cy="100" r="92" fill="#fbf3e6" />
      <circle cx="100" cy="100" r="76" fill="#8c3b14" />
      <circle cx="100" cy="100" r="68" fill="#e2732a" />
      <path d="M58 84c20-26 62-28 82-4s2 54-30 58-68-24-52-54z" fill="#ee9143" />
      <g fill="#fff4dc">
        <rect x="66" y="74" width="26" height="24" rx="5" transform="rotate(-14 79 86)" />
        <rect x="104" y="66" width="26" height="24" rx="5" transform="rotate(18 117 78)" />
        <rect x="112" y="104" width="26" height="24" rx="5" transform="rotate(-8 125 116)" />
        <rect x="74" y="112" width="26" height="24" rx="5" transform="rotate(24 87 124)" />
      </g>
      <path d="M94 100c6-12 18-14 24-10-2 10-12 16-24 10zM94 102c-10-4-18 2-20 8 8 4 16 0 20-8z" fill="#3f8a4d" />
      <path d="M60 128c14 14 34 20 52 14" stroke="#ffe9c4" strokeWidth="5" strokeLinecap="round" fill="none" />
    </>
  ),
  dosa: (
    <>
      <circle cx="100" cy="100" r="92" fill="#dfe6e2" />
      <circle cx="100" cy="100" r="80" fill="#f3f7f4" />
      <path d="M26 118 150 38c10-6 22 8 14 18L58 150c-14 10-44-20-32-32z" fill="#d98a2b" />
      <path d="M36 120 152 46M46 134 160 54" stroke="#f0b254" strokeWidth="6" strokeLinecap="round" />
      <path d="M70 104l14 18M98 86l14 16M124 68l12 14" stroke="#a85f16" strokeWidth="4" strokeLinecap="round" />
      <circle cx="136" cy="116" r="22" fill="#b9c6bf" />
      <circle cx="136" cy="116" r="17" fill="#fffdf6" />
      <circle cx="98" cy="152" r="20" fill="#b9c6bf" />
      <circle cx="98" cy="152" r="15" fill="#c9421f" />
      <circle cx="58" cy="66" r="19" fill="#b9c6bf" />
      <circle cx="58" cy="66" r="14" fill="#5b9d49" />
      <path d="M130 112l5 4 7-5" stroke="#5b9d49" strokeWidth="3" fill="none" strokeLinecap="round" />
    </>
  ),
  pizza: (
    <>
      <circle cx="100" cy="100" r="92" fill="#f4ead9" />
      <circle cx="100" cy="100" r="82" fill="#cf8638" />
      <circle cx="100" cy="100" r="71" fill="#c93a24" />
      <circle cx="100" cy="100" r="66" fill="#f7c95c" />
      <g fill="#fff2cf">
        <circle cx="72" cy="76" r="14" />
        <circle cx="128" cy="86" r="16" />
        <circle cx="92" cy="134" r="15" />
      </g>
      <g fill="#c22f22">
        <circle cx="100" cy="58" r="10" />
        <circle cx="60" cy="108" r="10" />
        <circle cx="126" cy="128" r="10" />
        <circle cx="98" cy="102" r="10" />
        <circle cx="146" cy="104" r="8" />
      </g>
      <g fill="#3f8a4d">
        <path d="M76 90c4-10 14-12 20-8-2 8-10 13-20 8zM112 110c8-6 16-2 18 4-6 5-14 4-18-4zM72 130c-2-8 3-15 10-16 3 8-1 14-10 16z" />
      </g>
      <path d="M100 20v160M31 60l138 80M31 140l138-80" stroke="#cf8638" strokeWidth="3" />
    </>
  ),
  thali: (
    <>
      <circle cx="100" cy="100" r="92" fill="#c3cdd2" />
      <circle cx="100" cy="100" r="83" fill="#e8eef0" />
      <circle cx="100" cy="116" r="32" fill="#fffdf4" />
      <circle cx="58" cy="72" r="24" fill="#a9b6bc" />
      <circle cx="58" cy="72" r="19" fill="#e39a2c" />
      <circle cx="106" cy="50" r="24" fill="#a9b6bc" />
      <circle cx="106" cy="50" r="19" fill="#4f8b43" />
      <circle cx="150" cy="84" r="24" fill="#a9b6bc" />
      <circle cx="150" cy="84" r="19" fill="#b8391f" />
      <path d="M40 116c22-6 32 26 18 42-16-8-26-26-18-42z" fill="#d9a059" />
      <g fill="#d9cfae">
        <ellipse cx="92" cy="110" rx="6" ry="2" />
        <ellipse cx="108" cy="122" rx="6" ry="2" transform="rotate(40 108 122)" />
        <ellipse cx="98" cy="130" rx="6" ry="2" transform="rotate(-30 98 130)" />
      </g>
    </>
  ),
};

export function FoodArt({ dish, className }) {
  return (
    <svg className={className} viewBox="0 0 200 200" aria-hidden="true">
      {DISHES[dish]}
    </svg>
  );
}
