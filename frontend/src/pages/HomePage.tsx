import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { catalogApi } from '../api/services';
import type { Product } from '../types/api';

type StoreView = 'home' | 'all' | 'deals' | 'new' | 'best-value';

export function HomePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const rawView = searchParams.get('view') as StoreView | null;
  const view: StoreView =
    rawView && ['all', 'deals', 'new', 'best-value'].includes(rawView) ? rawView : 'home';

  const [q, setQ] = useState(() => searchParams.get('q') ?? '');
  const [searchInput, setSearchInput] = useState(() => searchParams.get('q') ?? '');
  const [categoryId, setCategoryId] = useState(() => searchParams.get('categoryId') ?? '');
  const [brand, setBrand] = useState('');
  const [minPrice, setMinPrice] = useState('');
  const [maxPrice, setMaxPrice] = useState('');
  const [sort, setSort] = useState(() => searchParams.get('sort') ?? 'createdAt,desc');
  const [page, setPage] = useState(0);
  const [showFilters, setShowFilters] = useState(false);
  const [heroSlide, setHeroSlide] = useState(0);
  const [heroPaused, setHeroPaused] = useState(false);
  const [activeDealIdx, setActiveDealIdx] = useState(0);
  const [cardStripOffset, setCardStripOffset] = useState(0);

  useEffect(() => {
    const urlQ = searchParams.get('q') ?? '';
    const urlCat = searchParams.get('categoryId') ?? '';
    const urlSort = searchParams.get('sort');

    setQ(urlQ);
    setSearchInput(urlQ);
    setCategoryId(urlCat);
    setPage(0);

    if (urlSort) {
      setSort(urlSort);
    } else if (view === 'best-value') {
      setSort('price,asc');
    } else if (view === 'deals') {
      setSort('price,desc');
    } else {
      setSort('createdAt,desc');
    }

    if (view === 'best-value') {
      setMaxPrice('60');
    } else {
      setMaxPrice('');
    }
    setShowFilters(view === 'all');
  }, [searchParams, view]);

  const effectiveMaxPrice = view === 'best-value' && !maxPrice ? '60' : maxPrice || undefined;

  const { data: productsPage, isLoading, isError } = useQuery({
    queryKey: ['products', view, q, categoryId, brand, minPrice, effectiveMaxPrice, sort, page],
    queryFn: () =>
      catalogApi.searchProducts({
        q: q || undefined,
        categoryId: categoryId || undefined,
        brand: brand || undefined,
        minPrice: minPrice || undefined,
        maxPrice: effectiveMaxPrice,
        sort,
        page,
        size: 12,
      }),
  });

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    setQ(searchInput);
    setPage(0);
  };

  const resetFilters = () => {
    setQ('');
    setSearchInput('');
    setCategoryId('');
    setBrand('');
    setMinPrice('');
    setMaxPrice('');
    setSort('createdAt,desc');
    setPage(0);
    setSearchParams({});
  };

  const products = productsPage?.content ?? [];
  const heroSlideCount = 4;

  useEffect(() => {
    setHeroSlide(0);
  }, [view]);

  useEffect(() => {
    if (view !== 'home' || q || heroPaused || heroSlideCount <= 1) return;
    const timer = window.setInterval(() => {
      setHeroSlide((prev) => (prev + 1) % heroSlideCount);
    }, 5000);
    return () => window.clearInterval(timer);
  }, [view, q, heroPaused, heroSlideCount]);

  useEffect(() => {
    if (view !== 'deals') return;
    const timer = window.setInterval(() => {
      setActiveDealIdx((prev) => (prev + 1) % Math.max(1, Math.min(4, products.length)));
    }, 5000);
    return () => window.clearInterval(timer);
  }, [view, products.length]);

  const heroBannerSlides = [
    {
      badge: 'Curated Collection',
      title: 'Designed for Everyday Momentum.',
      quote: 'Great essentials shouldn’t wait — live stock, honest pricing, and instant delivery quotes in one place.',
      ctaLabel: 'Shop Now',
      ctaTo: '#catalog-grid',
      isAnchor: true,
      bannerTheme:
        '!bg-gradient-to-br !from-white/80 !via-[#DAF1DE]/65 !to-[#8EB69B]/35 dark:!from-[#163832]/80 dark:!via-[#0B2B26]/75 dark:!to-[#051F20]/85',
      orbClass: 'bg-[#8EB69B]/30 dark:bg-[#8EB69B]/20',
    },
    {
      badge: 'Trending Now',
      title: 'Top Deals, Verified Live.',
      quote: 'Discover high-demand picks with real-time inventory reservations and transparent delivery fees.',
      ctaLabel: 'Explore Top Deals',
      ctaTo: '/?view=deals',
      isAnchor: false,
      bannerTheme:
        '!bg-gradient-to-br !from-[#DAF1DE]/80 !via-[#8EB69B]/40 !to-[#235347]/25 dark:!from-[#235347]/75 dark:!via-[#163832]/80 dark:!to-[#051F20]/85',
      orbClass: 'bg-[#235347]/25 dark:bg-[#DAF1DE]/15',
    },
    {
      badge: 'Fresh Drops',
      title: 'New Arrivals Just Landed.',
      quote: 'Recently added essentials across every category — ready for instant checkout.',
      ctaLabel: 'View New Arrivals',
      ctaTo: '/?view=new',
      isAnchor: false,
      bannerTheme:
        '!bg-gradient-to-br !from-[#E8F6EC]/85 !via-[#C5E4CE]/60 !to-[#8EB69B]/45 dark:!from-[#0B2B26]/85 dark:!via-[#163832]/80 dark:!to-[#235347]/65',
      orbClass: 'bg-[#163832]/20 dark:bg-[#8EB69B]/25',
    },
    {
      badge: 'Smart Savings',
      title: 'Best Value Under 60.',
      quote: 'Everyday favorites priced thoughtfully without compromising on quality.',
      ctaLabel: 'Shop Best Value',
      ctaTo: '/?view=best-value',
      isAnchor: false,
      bannerTheme:
        '!bg-gradient-to-br !from-[#F2FAF4]/85 !via-[#DAF1DE]/75 !to-[#235347]/20 dark:!from-[#163832]/85 dark:!via-[#235347]/65 dark:!to-[#0B2B26]/90',
      orbClass: 'bg-[#8EB69B]/35 dark:bg-[#235347]/30',
    },
  ];

  const activeHeroMeta = heroBannerSlides[heroSlide % heroBannerSlides.length];
  const heroFeaturedProduct: Product | undefined =
    products.length > 0 ? products[heroSlide % products.length] : undefined;
  const dealSlides: Product[] = view === 'deals' ? products.slice(0, 4) : [];
  const trendingLead: Product | undefined = dealSlides[activeDealIdx % Math.max(1, dealSlides.length)];
  const bannerStripProducts: Product[] =
    products.length === 0
      ? []
      : Array.from({ length: Math.min(4, products.length) }, (_, idx) => products[(cardStripOffset + idx) % products.length]);
  const gridProducts: Product[] = products;

  const sectionTitle =
    view === 'all'
      ? 'All Products'
      : view === 'deals'
        ? 'Trending Deals'
        : view === 'new'
          ? 'New Arrivals'
          : view === 'best-value'
            ? 'Best Value Picks'
            : 'All Products in Store';

  return (
    <div className="space-y-10">
      {/* HOME VIEW ONLY: Compact Single Banner Rotating One After Another Every 3.5 Seconds */}
      {view === 'home' && !q && (
        <>
          <section
            onMouseEnter={() => setHeroPaused(true)}
            onMouseLeave={() => setHeroPaused(false)}
            className={`liquid-card liquid-banner liquid-hover-glow relative overflow-hidden rounded-3xl p-5 sm:p-7 ${activeHeroMeta.bannerTheme}`}
          >
          <div
            aria-hidden="true"
            className={`pointer-events-none absolute -top-20 -right-20 h-56 w-56 rounded-full blur-3xl transition-colors duration-500 ${activeHeroMeta.orbClass}`}
          />
          <div key={heroSlide} className="animate-banner-shift grid grid-cols-1 items-center gap-6 md:grid-cols-12">
            <div className="md:col-span-7 space-y-3">
              <span className="inline-block rounded-full bg-[#163832]/10 dark:bg-[#8EB69B]/20 px-3 py-0.5 text-[11px] font-semibold tracking-wider uppercase text-[var(--accent-primary)]">
                {activeHeroMeta.badge}
              </span>
              <h1 className="font-editorial text-3xl sm:text-4xl font-bold leading-[1.1] text-[var(--text-primary)]">
                {activeHeroMeta.title}
              </h1>
              <p className="text-sm italic text-[var(--text-secondary)] max-w-xl">
                &ldquo;{activeHeroMeta.quote}&rdquo;
              </p>
              <div className="pt-1 flex flex-wrap items-center gap-3">
                {activeHeroMeta.isAnchor ? (
                  <a
                    href={activeHeroMeta.ctaTo}
                    className="inline-flex items-center gap-2 rounded-full bg-[#0B2B26] px-5 py-2 text-sm font-semibold text-[#DAF1DE] shadow-md hover:bg-[#163832] transition-all duration-200 active:scale-95"
                  >
                    <span>{activeHeroMeta.ctaLabel}</span>
                    <span aria-hidden="true">→</span>
                  </a>
                ) : (
                  <Link
                    to={activeHeroMeta.ctaTo}
                    className="inline-flex items-center gap-2 rounded-full bg-[#0B2B26] px-5 py-2 text-sm font-semibold text-[#DAF1DE] shadow-md hover:bg-[#163832] transition-all duration-200 active:scale-95"
                  >
                    <span>{activeHeroMeta.ctaLabel}</span>
                    <span aria-hidden="true">→</span>
                  </Link>
                )}
                <Link
                  to="/?view=deals"
                  className="inline-flex items-center gap-1.5 rounded-full border border-[var(--border-strong)] px-4 py-2 text-sm font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-solid-hover)] transition-colors"
                >
                  Top Deals
                </Link>
              </div>
              <div className="pt-1 flex flex-wrap items-center gap-4 text-xs font-medium text-[var(--text-secondary)]">
                <span>✓ Live Inventory</span>
                <span>✓ Authoritative Pricing</span>
                <span>✓ Instant Delivery Quotes</span>
              </div>
            </div>

            <div className="md:col-span-5">
              {heroFeaturedProduct ? (
                <Link
                  to={`/products/${heroFeaturedProduct.id}`}
                  className="group flex items-center justify-between gap-4 rounded-2xl border border-white/60 bg-white/75 dark:bg-[#0B2B26]/80 dark:border-[#8EB69B]/25 p-4 shadow-sm transition-all duration-200 hover:-translate-y-0.5 hover:shadow-md"
                >
                  <div className="min-w-0 flex-1 space-y-1">
                    <span className="text-[10px] font-semibold uppercase tracking-wider text-[var(--accent-primary)]">
                      Featured Pick
                    </span>
                    <p className="line-clamp-2 font-editorial text-base font-bold text-[var(--text-primary)] group-hover:text-[var(--accent-primary)]">
                      {heroFeaturedProduct.name}
                    </p>
                    <p className="text-sm font-bold tabular-nums text-[var(--text-secondary)]">
                      {heroFeaturedProduct.currency} {Number(heroFeaturedProduct.price).toFixed(2)}
                    </p>
                    <span className="inline-block text-xs font-semibold text-[var(--accent-primary)]">
                      View Product →
                    </span>
                  </div>
                  <div className="flex h-28 w-28 sm:h-32 sm:w-32 shrink-0 items-center justify-center rounded-xl bg-white/85 p-2">
                    {heroFeaturedProduct.imageUrl ? (
                      <img
                        src={heroFeaturedProduct.imageUrl}
                        alt={heroFeaturedProduct.name}
                        className="h-full w-full object-contain transition-transform duration-300 group-hover:scale-105"
                      />
                    ) : (
                      <span className="text-lg font-bold text-[#051F20]">
                        {heroFeaturedProduct.name.slice(0, 2).toUpperCase()}
                      </span>
                    )}
                  </div>
                </Link>
              ) : (
                <div className="h-36 animate-pulse rounded-2xl bg-white/40" />
              )}
            </div>
          </div>

          <div className="mt-3 flex items-center justify-center gap-1.5">
            {heroBannerSlides.map((slide, idx) => {
              const isActive = idx === heroSlide;
              return (
                <button
                  key={slide.badge}
                  type="button"
                  aria-label={`Show banner slide ${idx + 1}: ${slide.badge}`}
                  onClick={() => setHeroSlide(idx)}
                  className={`relative h-1.5 overflow-hidden rounded-full transition-all duration-300 cursor-pointer ${
                    isActive
                      ? 'w-5 bg-[#0B2B26]/20 dark:bg-[#8EB69B]/25'
                      : 'w-1.5 bg-[#0B2B26]/25 dark:bg-[#8EB69B]/35 hover:bg-[#0B2B26]/55 dark:hover:bg-[#8EB69B]/65'
                  }`}
                >
                  {isActive && (
                    <span
                      key={`hero-dot-${heroSlide}-${heroPaused ? 'paused' : 'run'}`}
                      style={{ animationPlayState: heroPaused ? 'paused' : 'running' }}
                      className="animate-dot-progress absolute inset-0 rounded-full bg-[#0B2B26] dark:bg-[#DAF1DE]"
                    />
                  )}
                </button>
              );
            })}
          </div>
        </section>

          {/* Horizontal Liquid-Glass Banner Cards Strip with Mouse-Pointer Glow */}
          {bannerStripProducts.length > 0 && (
            <section className="relative">
              <div className="mb-3 flex items-center justify-between">
                <h2 className="font-editorial text-lg font-bold text-[var(--text-primary)]">
                  Featured Highlights
                </h2>
                {products.length > 4 && (
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      aria-label="Previous banner cards"
                      onClick={() => setCardStripOffset((prev) => (prev - 1 + products.length) % products.length)}
                      className="flex h-8 w-8 items-center justify-center rounded-full solid-panel text-sm font-bold text-[var(--text-primary)] hover:border-[#235347] cursor-pointer"
                    >
                      ‹
                    </button>
                    <button
                      type="button"
                      aria-label="Next banner cards"
                      onClick={() => setCardStripOffset((prev) => (prev + 1) % products.length)}
                      className="flex h-8 w-8 items-center justify-center rounded-full solid-panel text-sm font-bold text-[var(--text-primary)] hover:border-[#235347] cursor-pointer"
                    >
                      ›
                    </button>
                  </div>
                )}
              </div>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                {bannerStripProducts.map((item, idx) => {
                  const cardTints = [
                    '!bg-gradient-to-b !from-white/80 !to-[#DAF1DE]/55 dark:!from-[#163832]/75 dark:!to-[#0B2B26]/85',
                    '!bg-gradient-to-b !from-[#DAF1DE]/75 !to-[#8EB69B]/35 dark:!from-[#235347]/70 dark:!to-[#0B2B26]/85',
                    '!bg-gradient-to-b !from-[#EBF7EE]/85 !to-[#C3E2CB]/45 dark:!from-[#163832]/80 dark:!to-[#051F20]/90',
                    '!bg-gradient-to-b !from-[#F3FBF5]/85 !to-[#8EB69B]/30 dark:!from-[#235347]/65 dark:!to-[#163832]/85',
                  ];
                  return (
                    <Link
                      key={item.id}
                      to={`/products/${item.id}`}
                      className={`liquid-card liquid-hover-glow group flex flex-col justify-between rounded-3xl p-4 sm:p-5 ${cardTints[idx % cardTints.length]}`}
                    >
                    <div className="space-y-1.5">
                      <span className="inline-block rounded-full bg-[#235347] px-2.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-[#DAF1DE]">
                        {idx === 0 ? 'Top Pick' : idx === 1 ? 'Popular' : idx === 2 ? 'In Stock' : 'Featured'}
                      </span>
                      <h3 className="font-editorial text-lg font-bold leading-snug line-clamp-1 text-[var(--text-primary)] group-hover:text-[var(--accent-primary)]">
                        {item.name}
                      </h3>
                      <p className="text-xs text-[var(--text-secondary)] line-clamp-1">
                        {item.brand || 'Curated Essential'}
                      </p>
                    </div>

                    <div className="my-4 flex h-44 items-center justify-center rounded-2xl bg-white/80 p-3 shadow-xs">
                      {item.imageUrl ? (
                        <img
                          src={item.imageUrl}
                          alt={item.name}
                          className="h-full w-full object-contain transition-transform duration-300 group-hover:scale-105"
                        />
                      ) : (
                        <span className="text-2xl font-bold text-[#051F20]">
                          {item.name.slice(0, 2).toUpperCase()}
                        </span>
                      )}
                    </div>

                    <div className="flex items-center justify-between pt-1">
                      <span className="text-sm font-bold tabular-nums text-[var(--text-primary)]">
                        {item.currency} {Number(item.price).toFixed(2)}
                      </span>
                      <span className="text-xs font-semibold text-[var(--accent-primary)] group-hover:underline">
                        Explore →
                      </span>
                    </div>
                  </Link>
                  );
                })}
              </div>
            </section>
          )}
        </>
      )}

      {/* TOP DEALS VIEW ONLY: Single Compact Rotating Spotlight Banner (Every 3.5s) */}
      {view === 'deals' && trendingLead && (
        <section
          className="liquid-card liquid-banner liquid-hover-glow relative overflow-hidden rounded-3xl p-5 sm:p-7"
        >
          <div
            aria-hidden="true"
            className="pointer-events-none absolute -top-20 -right-20 h-56 w-56 rounded-full bg-[#8EB69B]/20 blur-3xl dark:bg-[#8EB69B]/15"
          />
          <div key={trendingLead.id} className="animate-banner-shift grid grid-cols-1 items-center gap-6 md:grid-cols-12">
            <div className="md:col-span-7 space-y-2.5">
              <span className="inline-block rounded-full bg-[#163832] px-3 py-0.5 text-[11px] font-semibold uppercase tracking-wider text-[#DAF1DE]">
                #{(activeDealIdx % Math.max(1, dealSlides.length)) + 1} Trending Product
              </span>
              <h1 className="font-editorial text-2xl sm:text-3xl font-bold text-[var(--text-primary)]">
                {trendingLead.name}
              </h1>
              <p className="text-sm text-[var(--text-secondary)] max-w-lg line-clamp-2">
                {trendingLead.description || 'Our most popular featured pick right now — verified stock and ready for instant checkout.'}
              </p>
              <div className="pt-1 flex flex-wrap items-center gap-4">
                <span className="text-xl font-bold tabular-nums text-[var(--text-primary)]">
                  {trendingLead.currency} {Number(trendingLead.price).toFixed(2)}
                </span>
                <Link
                  to={`/products/${trendingLead.id}`}
                  className="inline-flex items-center gap-2 rounded-full bg-[#0B2B26] px-5 py-2 text-sm font-semibold text-[#DAF1DE] shadow-md hover:bg-[#163832] transition-all"
                >
                  View Trending Deal →
                </Link>
              </div>
            </div>
            <Link
              to={`/products/${trendingLead.id}`}
              className="md:col-span-5 flex h-44 items-center justify-center rounded-2xl bg-white/80 p-4 shadow-sm transition-transform hover:scale-[1.02]"
            >
              {trendingLead.imageUrl ? (
                <img
                  src={trendingLead.imageUrl}
                  alt={trendingLead.name}
                  className="h-full w-full object-contain"
                />
              ) : (
                <span className="text-2xl font-bold text-[#051F20]">
                  {trendingLead.name.slice(0, 2).toUpperCase()}
                </span>
              )}
            </Link>
          </div>
          {dealSlides.length > 1 && (
            <div className="mt-3 flex items-center justify-center gap-1.5">
              {dealSlides.map((slide, idx) => {
                const isActive = idx === activeDealIdx % dealSlides.length;
                return (
                  <button
                    key={slide.id}
                    type="button"
                    aria-label={`Show trending deal ${idx + 1}`}
                    onClick={() => setActiveDealIdx(idx)}
                    className={`relative h-1.5 overflow-hidden rounded-full transition-all duration-300 cursor-pointer ${
                      isActive
                        ? 'w-5 bg-[#0B2B26]/20 dark:bg-[#8EB69B]/25'
                        : 'w-1.5 bg-[#0B2B26]/25 dark:bg-[#8EB69B]/35 hover:bg-[#0B2B26]/55 dark:hover:bg-[#8EB69B]/65'
                    }`}
                  >
                    {isActive && (
                      <span
                        key={`deal-dot-${activeDealIdx}`}
                        className="animate-dot-progress absolute inset-0 rounded-full bg-[#0B2B26] dark:bg-[#DAF1DE]"
                      />
                    )}
                  </button>
                );
              })}
            </div>
          )}
        </section>
      )}

      {/* NEW ARRIVALS & BEST VALUE VIEW HEADERS */}
      {(view === 'new' || view === 'best-value' || view === 'all') && (
        <section className="liquid-card liquid-banner rounded-3xl px-6 py-6 flex flex-wrap items-center justify-between gap-4">
          <div>
            <span className="text-[11px] font-semibold uppercase tracking-wider text-[var(--accent-primary)]">
              {view === 'new' ? 'Fresh Drops' : view === 'best-value' ? 'Smart Savings' : 'Full Store Catalog'}
            </span>
            <h1 className="mt-1 font-editorial text-3xl font-bold text-[var(--text-primary)]">
              {view === 'new'
                ? 'New Arrivals'
                : view === 'best-value'
                  ? 'Best Value Products'
                  : 'All Products'}
            </h1>
            <p className="mt-1 text-sm text-[var(--text-secondary)]">
              {view === 'new'
                ? 'Newest additions sorted by latest release.'
                : view === 'best-value'
                  ? 'Top everyday picks priced under 60.00, sorted lowest price first.'
                  : 'Search, filter, and sort every active product in our catalog.'}
            </p>
          </div>
          {view !== 'all' && (
            <Link
              to="/?view=all"
              className="rounded-full border border-[var(--border-strong)] px-4 py-2 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--bg-solid-hover)]"
            >
              View Full Catalog →
            </Link>
          )}
        </section>
      )}

      {/* Catalog Grid */}
      <section id="catalog-grid" className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="font-editorial text-2xl font-bold text-[var(--text-primary)]">
            {sectionTitle}
          </h2>
          <div className="flex items-center gap-3 text-xs font-medium">
            <button
              type="button"
              onClick={() => setShowFilters(!showFilters)}
              className="rounded-full border border-[var(--border-subtle)] bg-[var(--bg-elevated)] px-3.5 py-1.5 text-[var(--text-secondary)] hover:text-[var(--text-primary)] cursor-pointer"
            >
              {showFilters ? 'Hide Filters' : 'Filter & Sort'}
            </button>
            <button
              type="button"
              onClick={resetFilters}
              className="text-[var(--accent-primary)] hover:underline cursor-pointer"
            >
              Reset View
            </button>
          </div>
        </div>

        {showFilters && (
          <div className="flex flex-wrap items-end gap-3 rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-elevated)] p-4">
            <form onSubmit={handleSearch} className="flex items-end gap-2">
              <div>
                <label className="block text-xs font-medium text-[var(--text-secondary)]">Keyword</label>
                <input
                  type="text"
                  value={searchInput}
                  onChange={(e) => setSearchInput(e.target.value)}
                  placeholder="Keyword or SKU..."
                  className="mt-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-canvas)] px-3 py-1.5 text-sm"
                />
              </div>
              <button
                type="submit"
                className="rounded-xl bg-[#0B2B26] px-4 py-1.5 text-sm font-semibold text-[#DAF1DE] hover:bg-[#163832] cursor-pointer"
              >
                Apply
              </button>
            </form>

            <div>
              <label className="block text-xs font-medium text-[var(--text-secondary)]">Brand</label>
              <input
                type="text"
                value={brand}
                onChange={(e) => { setBrand(e.target.value); setPage(0); }}
                placeholder="Any brand"
                className="mt-1 w-32 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-canvas)] px-3 py-1.5 text-sm"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-[var(--text-secondary)]">Min Price</label>
              <input
                type="number"
                min="0"
                value={minPrice}
                onChange={(e) => { setMinPrice(e.target.value); setPage(0); }}
                placeholder="0"
                className="mt-1 w-24 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-canvas)] px-3 py-1.5 text-sm"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-[var(--text-secondary)]">Max Price</label>
              <input
                type="number"
                min="0"
                value={maxPrice}
                onChange={(e) => { setMaxPrice(e.target.value); setPage(0); }}
                placeholder="Any"
                className="mt-1 w-24 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-canvas)] px-3 py-1.5 text-sm"
              />
            </div>

            <div>
              <label className="block text-xs font-medium text-[var(--text-secondary)]">Sort</label>
              <select
                value={sort}
                onChange={(e) => { setSort(e.target.value); setPage(0); }}
                className="mt-1 rounded-xl border border-[var(--border-subtle)] bg-[var(--bg-canvas)] px-3 py-1.5 text-sm"
              >
                <option value="createdAt,desc">Newest</option>
                <option value="price,asc">Price: Low to High</option>
                <option value="price,desc">Price: High to Low</option>
                <option value="name,asc">Name: A to Z</option>
              </select>
            </div>
          </div>
        )}

        {isLoading && (
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-5">
            {Array.from({ length: 5 }).map((_, i) => (
              <div key={i} className="h-72 animate-pulse rounded-2xl border border-[var(--border-subtle)] bg-slate-200/40" />
            ))}
          </div>
        )}

        {isError && (
          <div className="rounded-2xl border border-rose-300 bg-rose-50 p-6 text-center text-sm text-rose-700">
            Unable to load products right now. Please verify the API Gateway is running.
          </div>
        )}

        {!isLoading && !isError && gridProducts.length === 0 && (
          <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-elevated)] p-10 text-center text-sm text-[var(--text-secondary)]">
            No active products match your filters.
          </div>
        )}

        {!isLoading && !isError && gridProducts.length > 0 && (
          <>
            <div className="grid grid-cols-1 gap-5 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-5">
              {gridProducts.map((p) => (
                <Link
                  key={p.id}
                  to={`/products/${p.id}`}
                  className="liquid-card group flex flex-col overflow-hidden rounded-3xl"
                >
                  <div className="relative flex h-48 items-center justify-center bg-white/55 p-4 backdrop-blur-xs">
                    {view === 'new' && (
                      <span className="absolute left-3 top-3 rounded-full bg-[#235347] px-2.5 py-0.5 text-[10px] font-semibold text-[#DAF1DE]">
                        New
                      </span>
                    )}
                    {view === 'best-value' && (
                      <span className="absolute left-3 top-3 rounded-full bg-[#0B2B26] px-2.5 py-0.5 text-[10px] font-semibold text-[#DAF1DE]">
                        Best Value
                      </span>
                    )}
                    {view === 'deals' && (
                      <span className="absolute left-3 top-3 rounded-full bg-[#163832] px-2.5 py-0.5 text-[10px] font-semibold text-[#DAF1DE]">
                        Trending
                      </span>
                    )}
                    {p.imageUrl ? (
                      <img
                        src={p.imageUrl}
                        alt={p.name}
                        className="h-full w-full rounded-xl object-contain transition-transform duration-300 ease-out group-hover:scale-105"
                      />
                    ) : (
                      <div className="flex h-20 w-20 items-center justify-center rounded-2xl bg-[#DAF1DE]/80 text-xl font-bold text-[#051F20] shadow-xs">
                        {p.name.slice(0, 2).toUpperCase()}
                      </div>
                    )}
                  </div>

                  <div className="flex flex-1 flex-col justify-between p-4">
                    <div>
                      <h3 className="line-clamp-2 text-sm font-semibold text-[var(--text-primary)] group-hover:text-[var(--accent-primary)]">
                        {p.name}
                      </h3>
                      {p.brand && <p className="mt-1 text-xs text-[var(--text-muted)]">{p.brand}</p>}
                    </div>
                    <div className="mt-4 flex items-center justify-between">
                      <span className="text-sm font-bold tabular-nums text-[var(--text-primary)]">
                        {p.currency} {Number(p.price).toFixed(2)}
                      </span>
                      <span className="flex h-8 w-8 items-center justify-center rounded-full bg-[#163832] text-[#DAF1DE] transition-transform group-hover:bg-[#235347] group-hover:scale-105">
                        <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                          <path strokeLinecap="round" strokeLinejoin="round" d="M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2 9m12-9l2 9" />
                        </svg>
                      </span>
                    </div>
                  </div>
                </Link>
              ))}
            </div>

            {productsPage && productsPage.totalPages > 1 && (
              <div className="flex items-center justify-center gap-2 pt-2">
                <button
                  disabled={page === 0}
                  onClick={() => setPage((prev) => Math.max(0, prev - 1))}
                  className="rounded-full border border-[var(--border-subtle)] bg-[var(--bg-elevated)] px-4 py-1.5 text-xs font-medium disabled:opacity-40 cursor-pointer"
                >
                  Previous
                </button>
                <span className="text-xs text-[var(--text-secondary)] tabular-nums">
                  Page {productsPage.number + 1} of {productsPage.totalPages}
                </span>
                <button
                  disabled={page + 1 >= productsPage.totalPages}
                  onClick={() => setPage((prev) => prev + 1)}
                  className="rounded-full border border-[var(--border-subtle)] bg-[var(--bg-elevated)] px-4 py-1.5 text-xs font-medium disabled:opacity-40 cursor-pointer"
                >
                  Next
                </button>
              </div>
            )}
          </>
        )}
      </section>

      {/* Value Proposition Bar (Home View) */}
      {view === 'home' && (
        <section className="glass-panel grid grid-cols-2 gap-4 rounded-3xl p-6 md:grid-cols-4">
          <div>
            <p className="text-sm font-semibold text-[var(--text-primary)]">Transparent Delivery</p>
            <p className="mt-0.5 text-xs text-[var(--text-secondary)]">Instant postal code quotes</p>
          </div>
          <div>
            <p className="text-sm font-semibold text-[var(--text-primary)]">Live Inventory</p>
            <p className="mt-0.5 text-xs text-[var(--text-secondary)]">Atomic stock reservation</p>
          </div>
          <div>
            <p className="text-sm font-semibold text-[var(--text-primary)]">Idempotent Checkout</p>
            <p className="mt-0.5 text-xs text-[var(--text-secondary)]">Safe 15-min PENDING_PAYMENT</p>
          </div>
          <div>
            <p className="text-sm font-semibold text-[var(--text-primary)]">Order Notifications</p>
            <p className="mt-0.5 text-xs text-[var(--text-secondary)]">Real-time email updates</p>
          </div>
        </section>
      )}
    </div>
  );
}
