import Link from 'next/link';
import { useTranslations } from 'next-intl';
import {
  ChevronRightIcon,
  Cross2Icon,
  ExitIcon,
  LockClosedIcon,
  MagicWandIcon,
  MixerHorizontalIcon,
} from '@/components/ui/icons';
import { Button } from '@/components/ui/radix-ui';
import type { AccountSection } from './accountNavigation';

export function AccountSidebar({
  backHref,
  section,
  securityError,
  username,
  onSignOut,
}: {
  backHref: string;
  section: AccountSection;
  securityError: boolean;
  username: string;
  onSignOut: (trigger: HTMLButtonElement) => void;
}) {
  const t = useTranslations('Account');
  const aiT = useTranslations('AiAssistant');
  const categories = [
    {
      id: 'preferences',
      icon: MixerHorizontalIcon,
      title: t('preferences'),
      hint: t('preferencesHint'),
    },
    { id: 'ai-assistant', icon: MagicWandIcon, title: aiT('title'), hint: t('assistantHint') },
    { id: 'security', icon: LockClosedIcon, title: t('security'), hint: t('securityHint') },
  ] as const;

  return (
    <aside className="account-sidebar">
      <header className="account-sidebar-heading">
        <h1>{t('title')}</h1>
        <Link
          className="account-security-back"
          href={backHref}
          aria-label={t('back')}
          title={t('back')}
        >
          <Cross2Icon />
        </Link>
      </header>
      <nav className="account-settings-nav" aria-label={t('sections')}>
        {categories.map(({ id, icon: Icon, title, hint }) => (
          <a key={id} href={`#${id}`} aria-current={section === id ? 'location' : undefined}>
            <Icon />
            <span>
              {title}
              <small>{hint}</small>
            </span>
            {id === 'security' && securityError ? (
              <span
                className="account-settings-error"
                role="img"
                aria-label={t('securityError')}
                title={t('securityError')}
              >
                !
              </span>
            ) : section === id ? (
              <ChevronRightIcon className="account-current" />
            ) : null}
          </a>
        ))}
      </nav>
      <div className="account-identity">
        <strong>{username}</strong>
        <Button
          type="button"
          variant="ghost"
          color="gray"
          onClick={(event) => onSignOut(event.currentTarget)}
        >
          <ExitIcon /> {t('signOut')}
        </Button>
      </div>
    </aside>
  );
}
