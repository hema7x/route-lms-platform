export const ICONS = {
  home: 'M4 11l9-7 9 7v10h-6v-6h-6v6H4z',
  courses: 'M4 5h7a2 2 0 0 1 2 2v13a2 2 0 0 0-2-2H4zM22 5h-7a2 2 0 0 0-2 2v13a2 2 0 0 1 2-2h7z',
  catalog: 'M4 4h7v7H4zM15 4h7v7h-7zM4 15h7v7H4zM15 15h7v7h-7z',
  certificates: 'M13 3a6 6 0 1 1 0 12a6 6 0 0 1 0-12zM9.500 14.500L8 23l5-3 5 3-1.500-8.500',
  groups: 'M9 12a4 4 0 1 0 0-8a4 4 0 0 0 0 8zM2 21c0-4 3-6 7-6s7 2 7 6M18 12a3.500 3.500 0 1 0-1-7M19 15c3 0 5 2 5 6',
  students: 'M13 4L2 9l11 5 11-5zM6 11v6c2 3 12 3 14 0v-6',
  overview: 'M4 22V12h4v10zM11 22V4h4v18zM18 22v-7h4v7z',
  logout: 'M10 4H5v18h5M16 8l5 5-5 5M21 13H10',
  schedule: 'M4 6h18v16H4zM4 11h18M9 3v5M17 3v5',
  notifications: 'M6 18v-6a7 7 0 0 1 14 0v6l2 2H4zM11 23h4',
  play: 'M8 5l13 8-13 8z',
  file: 'M6 3h9l6 6v14H6zM15 3v6h6M10 14h7M10 18h7',
  quiz: 'M4 4h18v18H4zM8 13l4 4 7-8',
  profile: 'M13 13a5 5 0 1 0 0-10a5 5 0 0 0 0 10zM4 23c0-5 4-7 9-7s9 2 9 7',
  application: 'M13 3a10 10 0 1 0 0 20a10 10 0 0 0 0-20zM13 8v6l4 2',
  people: 'M13 12a5 5 0 1 0 0-10a5 5 0 0 0 0 10zM4 23c0-5 4-8 9-8s9 3 9 8z',
  materials: 'M13 16V4M8 8l5-5 5 5M4 15v7h18v-7',
  assignments: 'M6 4h14v19H6zM10 2h6v4h-6zM10 14l2 2 4-5',
  payments: 'M3 6H23V20H3zM3 11H23M7 16H12',
  reports: 'M6 23V4M6 5c5-3 8 3 14 0v10c-6 3-9-3-14 0',
  moon: 'M21.500 15.500A9 9 0 1 1 10.500 4.500a7.500 7.500 0 0 0 11 11z',
  sun: 'M13 8a5 5 0 1 0 0 10a5 5 0 0 0 0-10zM13 2v2M13 22v2M2 13h2M22 13h2M5 5l1.500 1.500M19.500 19.500L21 21M5 21l1.500-1.500M19.500 6.500L21 5',
  teach: 'M13 4L2 9l11 5 11-5zM6 11v6c2 3 12 3 14 0v-6',
  pause: 'M8 5v16M18 5v16',
  clip: 'M21.500 12l-9 9a5.300 5.300 0 0 1-7.500-7.500l9-9a3.600 3.600 0 0 1 5.100 5.100l-8.800 8.800a1.700 1.700 0 0 1-2.400-2.400l8.200-8.200',
};

export type IconName = keyof typeof ICONS;

export const ART: Record<string, { back: string; light: string; shape: string }> = {
  cup: {
    back: '#b5401b',
    light: '#e06a2c',
    shape: '<path d="M150 70h150v70a62 62 0 0 1-62 62h-26a62 62 0 0 1-62-62z" fill="#fff3e4"/><path d="M225 70h75v70a62 62 0 0 1-62 62h-13z" fill="#f4d3b0"/><path d="M300 88h16a30 30 0 0 1 0 60h-18" fill="none" stroke="#fff3e4" stroke-width="13"/><ellipse cx="225" cy="71" rx="75" ry="13" fill="#5b2413"/><path d="M200 48c-14-16 14-22 0-40M236 48c-14-16 14-22 0-40" fill="none" stroke="#ffd9b5" stroke-width="8" stroke-linecap="round"/><path d="M130 214h190" stroke="#7d2a10" stroke-width="12" stroke-linecap="round"/>',
  },
  db: {
    back: '#0b3f73',
    light: '#1566a8',
    shape: '<path d="M140 62v120c0 18 38 32 86 32s86-14 86-32V62z" fill="#bfe3ff"/><path d="M226 62v152c48 0 86-14 86-32V62z" fill="#86c3ef"/><path d="M144 108c6 15 40 26 82 26s76-11 82-26M144 150c6 15 40 26 82 26s76-11 82-26" fill="none" stroke="#0b3f73" stroke-width="8"/><ellipse cx="226" cy="62" rx="86" ry="30" fill="#eef8ff"/>',
  },
  leaf: {
    back: '#0a5c3c',
    light: '#138a58',
    shape: '<path d="M130 190C110 90 190 30 320 24c8 110-50 190-160 180z" fill="#a8efc8"/><path d="M320 24c8 110-50 190-160 180z" fill="#5fd39a"/><path d="M108 224C150 160 210 110 280 64" fill="none" stroke="#0a5c3c" stroke-width="9" stroke-linecap="round"/><path d="M176 148l-4-46M216 114l-2-42M186 142l52 6" stroke="#0a5c3c" stroke-width="7" stroke-linecap="round"/>',
  },
  hex: {
    back: '#5a1f33',
    light: '#8e3350',
    shape: '<g stroke="#5a1f33" stroke-width="7" stroke-linejoin="round"><path d="M160 28l44 25v50l-44 25-44-25V53z" fill="#ffd3dc"/><path d="M250 28l44 25v50l-44 25-44-25V53z" fill="#ff9db1"/><path d="M205 105l44 25v50l-44 25-44-25v-50z" fill="#fff0f3"/><path d="M295 105l44 25v50l-44 25-44-25v-50z" fill="#ffb400"/></g>',
  },
  dial: {
    back: '#4d3a00',
    light: '#8a6800',
    shape: '<path d="M116 186a104 104 0 0 1 208 0z" fill="#fff4cf"/><path d="M220 82a104 104 0 0 1 104 104H220z" fill="#ffd766"/><path d="M142 186a78 78 0 0 1 156 0" fill="none" stroke="#4d3a00" stroke-width="8" stroke-dasharray="4 26"/><path d="M220 182l54-66" stroke="#c4281c" stroke-width="11" stroke-linecap="round"/><circle cx="220" cy="184" r="16" fill="#4d3a00"/>',
  },
  test: {
    back: '#1d3b4f',
    light: '#2f6680',
    shape: '<rect x="140" y="34" width="150" height="178" rx="14" fill="#e8f6fb"/><path d="M215 34h61a14 14 0 0 1 14 14v150a14 14 0 0 1-14 14h-61z" fill="#bfe0ec"/><rect x="180" y="22" width="70" height="26" rx="8" fill="#ffb400"/><path d="M162 88l12 12 20-24M162 132l12 12 20-24M162 176l12 12 20-24" fill="none" stroke="#0a7a4b" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/><path d="M212 92h56M212 136h56M212 180h40" stroke="#1d3b4f" stroke-width="9" stroke-linecap="round"/>',
  },
  book: {
    back: '#23304a',
    light: '#3f5580',
    shape: '<path d="M110 60c40-16 80-12 110 10v140c-30-22-70-26-110-10z" fill="#fff"/><path d="M330 60c-40-16-80-12-110 10v140c30-22 70-26 110-10z" fill="#cfdcff"/><path d="M134 96c20-6 42-4 62 6M134 130c20-6 42-4 62 6M306 96c-20-6-42-4-62 6M306 130c-20-6-42-4-62 6" fill="none" stroke="#23304a" stroke-width="7" stroke-linecap="round"/>',
  },
};
