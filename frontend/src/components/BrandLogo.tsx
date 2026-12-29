export function BrandLogo({ inverted = false }: { inverted?: boolean }) {
  return (
    <span className="inline-flex items-center gap-2.5 select-none">
      <span
        className={`flex h-9 w-9 items-center justify-center rounded-xl shadow-sm transition-transform duration-200 group-hover:scale-105 ${
          inverted
            ? 'bg-gradient-to-br from-[#235347] to-[#8EB69B] text-[#051F20]'
            : 'bg-gradient-to-br from-[#051F20] via-[#0B2B26] to-[#235347] text-[#DAF1DE] ring-1 ring-[#8EB69B]/35'
        }`}
      >
        <svg className="h-5 w-5" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <path
            d="M13.5 2.5L5.5 13h5.5l-1 8.5L18.5 11H13l.5-8.5z"
            fill="currentColor"
          />
        </svg>
      </span>
      <span className="leading-none">
        <span
          className={`font-heading text-2xl font-bold tracking-tight ${
            inverted ? 'text-[#DAF1DE]' : 'text-[var(--text-primary)]'
          }`}
        >
          blink<span className={inverted ? 'text-[#8EB69B]' : 'text-[#235347] dark:text-[#8EB69B]'}>out</span>
        </span>
      </span>
    </span>
  );
}
