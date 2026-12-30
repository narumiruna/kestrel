const route = 'M153 112l10-19 21-8 11-16 24 5 17-18 27 7 14-20 21-9';

// Both samples must keep their own palette when the surrounding page changes theme.
export function AppearancePreview({ dark }: { dark: boolean }) {
  const rail = dark ? '#141d2a' : '#f4f7fb';
  const paper = dark ? '#1c2837' : '#fff';
  const label = dark ? '#98adc0' : '#879cb6';
  const subtle = dark ? '#50657b' : '#ced9e8';
  const accent = dark ? '#8cb9ff' : '#2359d2';
  const active = dark ? '#2a4771' : '#dfedff';
  const line = dark ? '#ff9863' : '#d35c29';
  return (
    <svg aria-hidden="true" className="account-theme-preview" viewBox="0 0 330 144">
      <rect width="330" height="144" fill={dark ? '#263546' : '#f1eee6'} />
      <path
        fill={dark ? '#254742' : '#c5dfc1'}
        d="M93 43l21 3 18-11 11-23 23 6 21-18H93ZM305 144H228l11-22 13-11 10-25 11-4 12 10 21-7 24 8v51ZM261 0l-11 17 20 13 21-9 5-21ZM112 126l22-18 16 7-14 29h-24Z"
      />
      <g fill="none" stroke={dark ? '#465465' : '#fff'} strokeWidth="2.6" strokeLinejoin="round">
        <path
          stroke={dark ? '#1c5371' : '#a0d4e9'}
          strokeWidth="15"
          d="M113 -12C128 33 188 24 200 42S176 103 214 125L240 156"
        />
        <path d="M100 7L187 47L218 28L264 42L287 -3M105 22L177 56L219 39L256 51L271 56L302 12L334 21M102 39L172 68L205 57L284 79L321 47L334 49M100 56L158 80L191 66L230 80L267 90L287 113L331 97M100 75L144 90L177 88L239 100L266 121L301 133L334 120M98 91L169 112L234 113L263 135L328 148M132 145L166 21L183 -5M152 145L198 0M172 153L190 94M188 144L215 63L233 -4M202 109L246 -5M226 109L275 42L316 49L323 74L333 77M243 131L293 57L308 64L331 30M280 142L267 117L222 96L230 81M127 40L101 122M145 42L118 119M105 126L141 135L171 125L198 139M267 4L315 13L316 40M311 137L303 102L306 80L330 84" />
        <path
          strokeWidth="5"
          d="M106 97L158 80L183 58L229 46L247 28L303 31L338 13M180 -5L167 34L184 68L180 88L211 97L258 104L335 68"
        />
        <path
          stroke={dark ? '#586777' : '#ffdc9e'}
          strokeWidth="4"
          d="M97 122L163 93L184 85L195 69L219 74L236 56L263 63L277 43L298 34L319 0M140 152L137 118L145 80L169 52L187 12L232 -4M265 65L301 81L321 82L338 100"
        />
        <path d={route} stroke={paper} strokeWidth="6" />
        <path d={route} stroke={line} strokeWidth="3.5" />
      </g>
      <g fill={paper} stroke={line} strokeWidth="4">
        <circle cx="153" cy="112" r="4" />
        <circle cx="298" cy="34" r="4" />
      </g>
      <rect width="109" height="144" fill={paper} />
      <rect width="22" height="144" fill={rail} />
      <rect x="5" y="6" width="12" height="12" rx="3" fill="#0d3440" />
      <path fill="#fff" d="M7 15L10 12H8L11 10H9L15 9Q14 13 7 15" />
      <rect x="4" y="24" width="14" height="15" rx="3" fill={accent} />
      <path d="M8 31.5H14M11 28.5V34.5" stroke={paper} />
      <rect x="4" y="44" width="14" height="15" rx="3" fill={active} />
      <path fill="none" d="M7 51L11 48.5L15 51L11 53.5ZM7 53L11 55.5L15 53" stroke={accent} />
      <path d="M8 72L14 66" stroke={label} strokeWidth="2" />
      <circle cx="11" cy="133" r="5" fill={accent} />
      <rect x="29" y="8" width="72" height="12" rx="3" fill={rail} />
      <path d="M30 28H50" stroke={accent} strokeWidth="5" />
      <path d="M56 28H73M80 28H100" stroke={subtle} strokeWidth="5" />
      <rect x="26" y="59" width="78" height="21" rx="3" fill={active} />
      {[35, 45, 30, 39, 46].map((width, index) => (
        <g key={width} transform={`translate(31 ${42 + index * 22})`}>
          <circle cx="3" cy="4" r="3" fill={index % 2 ? accent : '#56a89b'} />
          <rect x="11" width={width} height="4" rx="2" fill={index === 1 ? accent : label} />
          <rect x="11" y="7" width={28 + index * 3} height="3" rx="1.5" fill={subtle} />
        </g>
      ))}
    </svg>
  );
}
