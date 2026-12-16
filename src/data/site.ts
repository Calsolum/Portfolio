/**
 * Every piece of copy, metadata and link on the site lives here.
 * Long-form prose lives alongside it as HTML fragments in src/content/,
 * imported from the WordPress export by scripts/extract-wordpress-content.py.
 */

export type WorkCategory = "games" | "poetry" | "fiction" | "scripts" | "projects";

export interface ExternalLink {
  label: string;
  href: string;
}

export interface Work {
  /** Matches the filename in src/content (`<slug>.html`). */
  slug: string;
  title: string;
  category: WorkCategory;
  /** Short kind label shown in monospace above the title. */
  kind: string;
  /** Card blurb on index pages. */
  blurb: string;
  /** Pull quote shown beside the work, where one earns its place. */
  quote?: { text: string; attribution: string };
  /** Tech or medium tags. */
  tags?: string[];
  /** Shown as a badge when a work is not finished, e.g. "In progress". */
  status?: string;
  links?: ExternalLink[];
  /** True when src/content holds the full text and the work gets a reading page. */
  readable: boolean;
}

export interface Project extends Work {
  category: "projects";
  stack: string;
  /** Path under /public/apps for projects that are playable in the browser. */
  app?: string;
  /** Screenshot shown above the write-up, for projects that have one worth seeing. */
  image?: { src: string; alt: string; width: number; height: number };
}

export interface Section {
  id: WorkCategory;
  /** The 01 — 05 numeral in the section rule. */
  index: string;
  title: string;
  /** Second line of the display heading. */
  titleLine2: string;
  intro: string;
}

export const profile = {
  name: "Tariq Singh",
  role: "Writer & Editor",
  location: "Brampton, Ontario",
  tagline: "Words in every medium",
  intro:
    "Editor and writer with a degree in Creative Writing and Publishing. Two years editing for publication, a 30-person anthology led to print, and a body of work that runs from interactive fiction to poetry, novel to stage.",
  email: "tariq@tariqsingh.ca",
  // Phone number and street address from the resume are deliberately not published here.
  links: {
    itch: "https://ns-kt.itch.io",
    linkedin: "https://www.linkedin.com/in/tariqsingh0",
    wordpress: "https://calsolum.wordpress.com",
    github: "https://github.com/calsolum",
  },
  resume: "/downloads/tariq-singh-resume.pdf",
} as const;

export const navLinks = [
  { href: "/games", label: "Games" },
  { href: "/poetry", label: "Poetry" },
  { href: "/fiction", label: "Fiction" },
  { href: "/scripts", label: "Scripts" },
  { href: "/projects", label: "Projects" },
  { href: "/devlog", label: "Dev Log" },
  { href: "/about", label: "About" },
] as const;

export const sections: Section[] = [
  {
    id: "games",
    index: "01",
    title: "Interactive",
    titleLine2: "Worlds",
    intro:
      "Games by Nameless Knight Studio, my one-person indie studio. Two games in development, built in Visual Novel Maker and RPG Maker. Each one a short, self-contained experience built around consequence.",
  },
  {
    id: "poetry",
    index: "02",
    title: "A Collection of",
    titleLine2: "Poems",
    intro:
      "Short poems at the intersection of the natural world and the human one. Seasons change. Emotions shift like weather.",
  },
  {
    id: "fiction",
    index: "03",
    title: "Long-Form",
    titleLine2: "Fiction",
    intro:
      "An ongoing fantasy novel series and a mystery novella. Both available to read in full.",
  },
  {
    id: "scripts",
    index: "04",
    title: "Stage &",
    titleLine2: "Screen",
    intro:
      "A stage adaptation of a classic Japanese folktale, and an original short film about a retired detective who finds the case he never solved.",
  },
  {
    id: "projects",
    index: "05",
    title: "Technical",
    titleLine2: "Projects",
    intro:
      "Eight projects built with Claude as the coding partner: Tariq writes the brief, makes the design calls and tests on real devices, and Claude writes the code. A self-hosted smart home system, a digital party game, a board game companion app, a Raspberry Pi game assistant, a team planner for Fate/Grand Order, a finder for weekday food deals, add-ons for a car dashcam, and a base tracker for the Smash Up card game.",
  },
];

/**
 * Both games link straight to their itch.io pages and play in the browser:
 * Mansion of Fate hosts the playable prologue, and Choices hosts the current
 * build. Both are still in development, hence the "In progress" status.
 */
export const works: Work[] = [
  {
    slug: "mansion-of-fate",
    title: "Mansion of Fate",
    category: "games",
    kind: "Visual Novel",
    blurb:
      "A group of friends follow the reckless Erica into an abandoned mansion that appeared overnight. Trapped in a shifting labyrinth, separated, and forced to survive lethal puzzles — every choice shapes who makes it out. Multiple endings, a hidden true ending, and a story that remembers what you did last time.",
    tags: ["Visual Novel Maker", "Ren'Py", "Branching Narrative"],
    status: "In progress",
    links: [{ label: "Play the prologue on itch.io", href: "https://ns-kt.itch.io/mansion-of-fate" }],
    readable: true,
  },
  {
    slug: "choices",
    title: "Choices",
    category: "games",
    kind: "RPG",
    blurb:
      "A short RPG built on a single principle — every choice is final. Enemies can be fought or reasoned with, alliances can be forged or burned, but nothing can be undone. A compact, replayable experience that puts consequence at the centre of every decision.",
    tags: ["RPG Maker", "Short Form"],
    status: "In progress",
    links: [{ label: "Play on itch.io", href: "https://ns-kt.itch.io/choices" }],
    readable: true,
  },
  {
    slug: "seasons-of-everything",
    title: "Seasons of Everything",
    category: "poetry",
    kind: "Poetry Collection",
    blurb:
      "A collection of short poems that move between the natural world and the human one — using forests, seasons, moonlight, and stone to speak about society, memory, emotion, and growth. Quiet in its observations and deliberate in its turns.",
    quote: {
      text: "The caged canary sleeps under cold bars.\n…\nOutside the security of the cell lies adventure and the door was open.\n…\nThis canary will not be content in a cage.",
      attribution: '"Bravery", from Seasons of Everything',
    },
    readable: true,
  },
  {
    slug: "the-infinite-cycle",
    title: "The Infinite Cycle",
    category: "fiction",
    kind: "Novel Series — Prologue & Chapters 1–2",
    blurb:
      "What happens after the end of an epic? Another story begins. A warrior reborn into an unfamiliar world with all his memories intact — navigating childhood, secrets, and the slow reconstruction of a life he never asked for.",
    quote: {
      text: "A demon's face!\n'What the hell? Shit, I need to move! I need to escape! This demon is going to kill me!'",
      attribution: "The Infinite Cycle",
    },
    readable: true,
  },
  {
    slug: "veritas-case-files",
    title: "Veritas Case Files: Forest of the Dead",
    category: "fiction",
    kind: "Mystery Novella — Chapter 7 of 12",
    blurb:
      "Ghosts are terrorizing the residents of a countryside mansion. The client is frightened. The detective is reckless — and one of the apparitions seems to know it. A traditional mystery told through the eyes of Toni, Veritas' assistant, revealing its detective slowly, one unguarded moment at a time.",
    quote: {
      text: '"You." Toni pointed at Veritas with his extended hand. "Threw." He mimed an overhand throw. "Pebbles." He pinched his fingers together in front of him. "At my." He motioned to his body with outstretched fingers. "Face."',
      attribution: "Veritas Case Files: Forest of the Dead",
    },
    readable: true,
  },
  {
    slug: "the-tongue-cut-sparrow",
    title: "The Tongue-Cut Sparrow",
    category: "scripts",
    kind: "Stage Play — Adaptation",
    blurb:
      "A stage adaptation of the classic Japanese folktale. Two sisters, a sparrow, and a lesson about kindness, greed, and consequence — reimagined for the contemporary stage.",
    links: [{ label: "Download script (PDF)", href: "/downloads/the-tongue-cut-sparrow.pdf" }],
    readable: true,
  },
  {
    slug: "overlooked",
    title: "Overlooked",
    category: "scripts",
    kind: "Short Film Script — Original",
    blurb:
      "A retired detective stumbles on a breakthrough in a cold case he never solved. A 7-minute short film about obsession, absence, and the moment a man realizes the case that defined him may have cost him everything that mattered more.",
    links: [{ label: "Download script (PDF)", href: "/downloads/overlooked.pdf" }],
    readable: true,
  },
];

export const projects: Project[] = [
  {
    slug: "kitchen-hub",
    title: "Kitchen Hub",
    category: "projects",
    kind: "Self-hosted · Raspberry Pi 5",
    blurb:
      "A fully self-hosted smart kitchen management system built on a Raspberry Pi 5 — no subscriptions, no cloud dependency. Custom touchscreen dashboard with a kitchen timer and stopwatch, on-device voice control, live grocery deal matching, and smart home automation. Fridge-mounted, running entirely on a private home network.",
    stack: "Docker · Flask · Grocy · Mealie · faster-whisper · Home Assistant · Tailscale",
    tags: ["Docker", "Flask", "Home Assistant", "Raspberry Pi"],
    // Runs on a private home network, so the source is the only thing to link to.
    links: [{ label: "View source on GitHub", href: "https://github.com/Calsolum/kitchen-hub" }],
    // Captured with the dashboard's demo mode on, so the camera tiles show
    // placeholders rather than real footage from the house.
    image: {
      src: "/images/kitchen-hub.png",
      alt: "The Kitchen Hub dashboard: stock status, shopping list, meal plan, Flipp deals, and a live view panel with the camera feeds hidden.",
      width: 1904,
      height: 898,
    },
    readable: true,
  },
  {
    slug: "drunkquest",
    title: "DrunkQuest",
    category: "projects",
    kind: "Browser App · Party Game",
    blurb:
      "A fully playable browser adaptation of the DrunkQuest fantasy drinking card game. 8 hero classes, 8 realm cards, 22 treasure cards, 18 monsters and bosses, with complete turn management, hero abilities, and monster combat faithful to the original physical game.",
    stack: "Vanilla HTML · CSS · JavaScript · No dependencies",
    tags: ["JavaScript", "Single File", "Game"],
    app: "/apps/drunkquest.html",
    image: {
      src: "/images/drunkquest.png",
      alt: "A DrunkQuest round in progress: Aria's turn in the action phase, with the Skeleton Bartender drawn at a drink value of 3 and the top of her treasure hand below.",
      width: 2560,
      height: 1600,
    },
    readable: true,
  },
  {
    slug: "tragedy-looper",
    title: "Tragedy Looper Player Aid",
    category: "projects",
    kind: "Board Game Companion · Browser Tool",
    blurb:
      "A digital companion for Tragedy Looper that replaces the physical board, tokens, cards, and rulebook during play. 13 official scripts preloaded, drag-and-drop character movement, a real-time win-condition engine, and all 28 characters' Goodwill abilities coded. Runs offline.",
    stack: "Vanilla HTML · CSS · JavaScript · No dependencies · 270KB",
    tags: ["JavaScript", "Single File", "Deduction"],
    app: "/apps/tragedy-looper.html",
    image: {
      src: "/images/tragedy-looper.png",
      alt: "The Tragedy Looper game board on Day 2 of 3: characters laid out by location (Hospital, Shrine, City, School) with unease, intrigue and goodwill counters, and Next Day and Advice buttons along the bottom.",
      width: 2560,
      height: 1600,
    },
    readable: true,
  },
  {
    slug: "alice-is-missing",
    title: "Alice is Missing Table Assistant",
    category: "projects",
    kind: "Game Assistant · Raspberry Pi",
    blurb:
      "A LAN companion for the silent roleplaying game, hosted on a Raspberry Pi. A shared table screen keeps the 90-minute clock and soundtrack in sync, players join by QR code or NFC tag and text in character through a built-in messenger, and each phone buzzes when its timed clue is due.",
    stack: "Node.js · Server-Sent Events · Vanilla HTML · CSS · JavaScript · No dependencies",
    tags: ["Node.js", "Raspberry Pi", "Real-time"],
    // Needs its LAN server, so the source is the thing to link to.
    links: [
      {
        label: "View source on GitHub",
        href: "https://github.com/calsolum/portfolio/tree/portfolio/alice-is-missing",
      },
    ],
    image: {
      src: "/images/alice-is-missing.png",
      alt: "The table screen mid-game: a large 79:31 countdown, the next clue at 70:00, and a red badge showing the 80-minute clue is out.",
      width: 1280,
      height: 800,
    },
    readable: true,
  },
  {
    slug: "fgo-team-builder",
    title: "FGO Team Builder",
    category: "projects",
    kind: "Web App · Game Planner",
    blurb:
      "A planner for Fate/Grand Order farming. Enter the servants and craft essences you own, pick a quest, and it searches for teams, CEs and skill orders that clear every wave with one NP each, in the fewest skill taps. Damage is checked at the lowest random roll, so every plan it lists works on any roll.",
    stack: "Next.js · TypeScript · Web Workers · Atlas Academy API",
    tags: ["TypeScript", "Optimisation", "Web Workers"],
    app: "/fgo",
    readable: true,
  },
  {
    slug: "daily-deals",
    title: "Daily Deals",
    category: "projects",
    kind: "Web App · Local Food Deals",
    blurb:
      "Finds weekday food specials near you: wing nights, taco Tuesdays, lunch combos. Type a place or use your location and it lists a hand-checked set of deals from the restaurants' own sites, nearest first, each linked to the page it came from. A Claude-powered web search for everything else is built and tested but switched off for now, so the checked list is what runs.",
    stack: "Next.js · TypeScript · OpenStreetMap · Claude API",
    tags: ["TypeScript", "Claude API", "OpenStreetMap"],
    app: "/deals",
    readable: true,
  },
  {
    slug: "teslausb-dashcam",
    title: "TeslaUSB Dashcam Add-ons",
    category: "projects",
    kind: "Raspberry Pi · Car Dashcam",
    blurb:
      "Fixes and add-ons for TeslaUSB, an open-source project that turns a Raspberry Pi into a car's dashcam drive. Tracked down why the SD card kept filling, tuned snapshot retention, and added a pipeline that merges every camera's clips into single videos on the home PC after each upload.",
    stack: "Linux · systemd · Bash · Python · ffmpeg · Windows Task Scheduler",
    tags: ["Raspberry Pi", "Linux", "ffmpeg"],
    // Runs in a car and on a home network, and the scripts aren't published, so there is nothing to link to.
    readable: true,
  },
  {
    slug: "smash-up-tracker",
    title: "Smash Up Base Tracker",
    category: "projects",
    kind: "Web App · Card Game Companion",
    blurb:
      "A table-side tracker for the Smash Up card game. Tap in each player's power on every base and it flags the moment one breaks, scores it by the rulebook, ties included, and keeps the race to 15. Every base and faction from every set is built in. Pass one phone around, or share the game by QR code so every phone at the table shows the same board.",
    stack: "Next.js · TypeScript · Upstash Redis",
    tags: ["TypeScript", "Real-time", "Board Games"],
    app: "/smash-up",
    readable: true,
  },
];

export const stats = [
  { value: "2", label: "Games" },
  { value: "1", label: "Poetry Collection" },
  { value: "2", label: "Novel Chapters" },
  { value: "1", label: "Novella" },
  { value: "1", label: "Stage Adaptation" },
  { value: "1", label: "Film Script" },
  { value: "8", label: "Projects" },
];

export interface ExperienceEntry {
  role: string;
  org: string;
  period: string;
  bullets: string[];
}

export const experience: ExperienceEntry[] = [
  {
    role: "Legal File Clerk",
    org: "Bhacepatti Singh & Co., Trinidad and Tobago (remote)",
    period: "Sep 2018 – Present",
    bullets: [
      "Organise and maintain client and case files for a Trinidad and Tobago law firm, working remotely since 2018.",
      "Proofread and format legal correspondence and documents so they're accurate before filing.",
      "Track filing deadlines and keep records current so lawyers can find what they need quickly.",
    ],
  },
  {
    role: "Senior Content Editor",
    org: "Mobile Gaming News Network",
    period: "Jul 2019 – Dec 2020",
    bullets: [
      "Proofread, edited and suggested changes to articles before final publication.",
      "Scheduled and published approved web articles.",
      "Coordinated with other writers and editors to maintain a constant publishing schedule and a consistent voice across contributors.",
    ],
  },
  {
    role: "Editor",
    org: "Savant-Garde",
    period: "Oct 2018 – Oct 2019",
    bullets: [
      "Proofread and edited book reviews for tone and clarity before final publication.",
    ],
  },
  {
    role: "Editorial Project Lead",
    org: "Sheridan College Graduate Anthology",
    period: "2022 (6 months)",
    bullets: [
      "Led a 30-member team through publication of a graduate anthology spanning multiple genres.",
      "Held the project to its timelines and quality standards from submission through print.",
    ],
  },
  {
    role: "Document Control Administration",
    org: "Anti-Corrosion Technical Services",
    period: "Nov – Dec 2013",
    bullets: [
      "Created, modified and released controlled documents and certificates.",
      "Scanned and organised document archives.",
      "Provided IT support for missing, corrupted and deleted files, and implemented security measures preventing unauthorised modification of documents.",
    ],
  },
];

export interface EducationEntry {
  credential: string;
  field: string;
  institution: string;
  year: string;
}

export const education: EducationEntry[] = [
  {
    credential: "Honours Bachelor",
    field: "Creative Writing and Publishing",
    institution: "Sheridan Institute of Technology and Advanced Learning",
    year: "2023",
  },
  {
    credential: "Graduate Certificate",
    field: "Creative Writing",
    institution: "Humber College",
    year: "2018",
  },
  {
    credential: "Diploma",
    field: "Computer Programming",
    institution: "Sheridan Institute of Technology and Advanced Learning",
    year: "2017",
  },
  {
    credential: "Certificate",
    field: "Project Management",
    institution: "Sheridan Institute of Technology and Advanced Learning",
    year: "2017",
  },
];

export const skillGroups = [
  {
    label: "Narrative",
    items: [
      "Interactive Fiction",
      "Branching Narrative",
      "Dialogue & Event Scripting",
      "Non-Linear Storytelling",
      "Playtesting & Iteration",
    ],
  },
  {
    label: "Editorial",
    items: [
      "Editorial Management",
      "Copy & Line Editing",
      "Editorial Consistency",
      "Publication Scheduling",
      "Cross-Team Collaboration",
    ],
  },
  {
    label: "Technical",
    items: [
      "Unreal Engine (self-taught)",
      "Ren'Py",
      "HTML / CSS / JavaScript",
      "Python",
      "Java",
      "C#",
      "SQL",
      "Docker",
      "Networking",
    ],
  },
];
