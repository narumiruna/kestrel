import {
  readWorkspaceRequest,
  type WorkspaceLocation,
  workspaceParams,
} from '../../../components/cartographer/workspace.ts';

export type AccountSection = 'preferences' | 'security' | 'ai-assistant';

const SECURITY_TARGETS = new Set([
  'security',
  'sign-in-heading',
  'sessions-heading',
  'devices-heading',
]);

export function oidcAccountHref(workspace: WorkspaceLocation, linked: boolean) {
  const params = workspaceParams(workspace);
  if (linked) params.set('oidc', 'linked');
  return `/dashboard/account${params.size ? `?${params}` : ''}#security`;
}

const AI_WORKSPACE_KEY = 'kestrel.web.ai-workspace';

export function rememberAiWorkspace(
  attempt: string,
  session: string,
  workspace: WorkspaceLocation,
) {
  try {
    const search = workspaceParams(workspace).toString();
    window.sessionStorage.setItem(AI_WORKSPACE_KEY, JSON.stringify({ attempt, session, search }));
  } catch {
    // An unavailable tab store must not prevent provider authorization.
  }
}

export function restoreAiWorkspace(url: URL, session: string | undefined) {
  const attempt = url.searchParams.get('aiAttempt');
  if (!attempt || !session) return;
  try {
    const saved = JSON.parse(window.sessionStorage.getItem(AI_WORKSPACE_KEY) ?? 'null');
    if (saved?.attempt !== attempt || saved.session !== session || typeof saved.search !== 'string')
      return;
    for (const [key, value] of workspaceParams(readWorkspaceRequest(saved.search))) {
      url.searchParams.set(key, value);
    }
    window.sessionStorage.removeItem(AI_WORKSPACE_KEY);
  } catch {
    // The AI panel can still handle the attempt without a saved map view.
  }
}

export function resolveAccountNavigation(location: URL) {
  const url = new URL(location.href);
  const linked = url.searchParams.get('oidc') === 'linked';
  if (linked) {
    url.searchParams.delete('oidc');
    url.hash = '#security';
  }
  const target = url.hash.slice(1);
  const section: AccountSection = SECURITY_TARGETS.has(target)
    ? 'security'
    : target === 'ai-assistant'
      ? 'ai-assistant'
      : 'preferences';
  return {
    workspace: readWorkspaceRequest(url.search),
    section,
    linked,
    target: SECURITY_TARGETS.has(target) ? target : section,
    href: `${url.pathname}${url.search}${url.hash}`,
  };
}
