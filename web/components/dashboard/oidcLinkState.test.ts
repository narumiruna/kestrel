import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import test from 'node:test';
import { readWorkspaceRequest } from '../cartographer/workspace.ts';
import {
  clearOidcLinkState,
  parseOidcLinkCallback,
  readOidcLinkAttempt,
  readOidcLinkExchange,
  saveOidcLinkAttempt,
  saveOidcLinkExchange,
} from './oidcLinkState.ts';

const CLIENT_NONCE = 'link:1234567890abcdef1234567890abcdef';
const ATTEMPT_HASH = createHash('sha256').update(CLIENT_NONCE).digest('hex');
const TICKET = 'exchange-ticket-value-1234567890123456';

test('only the link attempt keeps the workspace, including across an exchange retry', () => {
  const values = new Map<string, string>();
  const workspace = readWorkspaceRequest('?kind=places&selected=a%26b&panel=editor&library=places');
  withSessionStorage(
    {
      getItem: (key) => values.get(key) ?? null,
      removeItem: (key) => values.delete(key),
      setItem: (key, value) => values.set(key, value),
    },
    () => {
      assert.equal(saveOidcLinkAttempt(CLIENT_NONCE, workspace), true);
      const exchange = { clientNonce: CLIENT_NONCE, exchangeTicket: TICKET };
      assert.equal(saveOidcLinkExchange(exchange), true);
      assert.deepEqual(readOidcLinkExchange(), exchange);
      assert.deepEqual(readOidcLinkAttempt(), { clientNonce: CLIENT_NONCE, workspace });
      clearOidcLinkState();
      assert.equal(values.size, 0);
    },
  );
});

test('link attempts from before the update still work; malformed attempts fail closed', () => {
  let raw = CLIENT_NONCE;
  withSessionStorage({ getItem: () => raw, removeItem() {}, setItem() {} }, () => {
    assert.deepEqual(readOidcLinkAttempt(), {
      clientNonce: CLIENT_NONCE,
      workspace: readWorkspaceRequest(''),
    });
    for (raw of ['{', 'null', '{"clientNonce":"bad"}']) assert.equal(readOidcLinkAttempt(), null);
  });
});

test('reports failure when session storage is unavailable', () => {
  withSessionStorage(
    {
      removeItem() {},
      setItem() {
        throw new Error('storage unavailable');
      },
    },
    () => assert.equal(saveOidcLinkAttempt(CLIENT_NONCE), false),
  );
});

test('clears a partially saved link attempt before reporting failure', () => {
  const values = new Map<string, string>();
  let removeCalls = 0;
  withSessionStorage(
    {
      removeItem(key) {
        removeCalls += 1;
        if (removeCalls === 1) {
          throw new Error('storage unavailable');
        }
        values.delete(key);
      },
      setItem(key, value) {
        values.set(key, value);
      },
    },
    () => {
      assert.equal(saveOidcLinkAttempt(CLIENT_NONCE), false);
      assert.equal(values.size, 0);
    },
  );
});

test('parses a callback bound to the pending link attempt', async () => {
  await assert.doesNotReject(async () => {
    assert.deepEqual(
      await parseOidcLinkCallback(`#attempt=${ATTEMPT_HASH}&ticket=${TICKET}`, CLIENT_NONCE),
      { exchangeTicket: TICKET, type: 'success' },
    );
  });
});

test('rejects a callback bound to another browser attempt', async () => {
  assert.deepEqual(
    await parseOidcLinkCallback(
      `#attempt=${createHash('sha256').update('another-attempt').digest('hex')}&ticket=${TICKET}`,
      CLIENT_NONCE,
    ),
    { type: 'invalid' },
  );
});

test('parses provider cancellation and rejects extra fragment values', async () => {
  assert.deepEqual(
    await parseOidcLinkCallback(`#attempt=${ATTEMPT_HASH}&error=access_denied`, CLIENT_NONCE),
    { errorCode: 'access_denied', type: 'error' },
  );
  assert.deepEqual(
    await parseOidcLinkCallback(
      `#attempt=${ATTEMPT_HASH}&ticket=${TICKET}&user=user-1`,
      CLIENT_NONCE,
    ),
    { type: 'invalid' },
  );
});

function withSessionStorage(
  sessionStorage: {
    getItem?(key: string): string | null;
    removeItem(key: string): void;
    setItem(key: string, value: string): void;
  },
  action: () => void,
): void {
  const originalWindow = Object.getOwnPropertyDescriptor(globalThis, 'window');
  Object.defineProperty(globalThis, 'window', {
    configurable: true,
    value: { sessionStorage },
  });

  try {
    action();
  } finally {
    if (originalWindow == null) {
      Reflect.deleteProperty(globalThis, 'window');
    } else {
      Object.defineProperty(globalThis, 'window', originalWindow);
    }
  }
}
