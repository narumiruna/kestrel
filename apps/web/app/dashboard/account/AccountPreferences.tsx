'use client';

import { RadioCards } from '@radix-ui/themes';
import { useTranslations } from 'next-intl';
import { LanguageSelector } from '@/components/LanguageSelector';
import { useTheme } from '@/components/ThemeProvider';
import { CheckIcon, GlobeIcon, MoonIcon, SunIcon } from '@/components/ui/icons';
import { AppearancePreview } from './AppearancePreview';

export function AccountPreferences() {
  const t = useTranslations('Account');
  const { isHydrated, theme, setTheme } = useTheme();

  return (
    <section aria-labelledby="preferences-heading">
      <h2 className="account-section-title" id="preferences-heading">
        {t('preferences')}
      </h2>
      <div className="panel account-preferences">
        <div className="account-language">
          <GlobeIcon />
          <LanguageSelector />
        </div>
        <h3 id="appearance-heading">
          <SunIcon />
          {t('appearance')}
        </h3>
        <p id="appearance-help" className="muted">
          {t('appearanceHelp')}
        </p>
        <RadioCards.Root
          aria-labelledby="appearance-heading"
          aria-describedby="appearance-help"
          className="account-appearance-options"
          columns="2"
          value={theme}
          disabled={!isHydrated}
          onValueChange={(value) => {
            if (value === 'light' || value === 'dark') setTheme(value);
          }}
        >
          {(['light', 'dark'] as const).map((value) => (
            <RadioCards.Item
              key={value}
              value={value}
              onClick={() => {
                // An explicit click also saves the current system-derived value.
                if (theme === value) setTheme(value);
              }}
            >
              <AppearancePreview dark={value === 'dark'} />
              <span className="account-theme-label">
                {value === 'light' ? <SunIcon /> : <MoonIcon />}
                {t(value)}
                <span className="account-theme-check">
                  <CheckIcon />
                </span>
              </span>
            </RadioCards.Item>
          ))}
        </RadioCards.Root>
      </div>
    </section>
  );
}
