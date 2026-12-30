'use client';

import { useTranslations } from 'next-intl';
import { type FormEvent, useEffect, useId, useRef, useState } from 'react';
import type { RouteDraftWaypoint } from '@/components/dashboard/routeDraftState';
import { parseWaypointInput, type WaypointField } from '@/components/dashboard/waypointInput';
import { Button, DialogFrame, TextInput } from '@/components/ui/radix-ui';
import type { RouteWaypoint } from '@/lib/api';

export type CoordinateDialogState =
  | { kind: 'add'; index: number }
  | { kind: 'edit'; index: number; waypoint: RouteDraftWaypoint };

type FormProps = {
  state: CoordinateDialogState;
  onOpenChange: (open: boolean) => void;
  onSave: (waypoint: RouteWaypoint) => void;
};

export function WaypointCoordinateDialog({
  state,
  restoreFocusElement,
  onOpenChange,
  onSave,
}: Omit<FormProps, 'state'> & {
  state: CoordinateDialogState | null;
  restoreFocusElement: HTMLElement | null;
}) {
  const t = useTranslations('routeEditor');
  return (
    <DialogFrame
      description={t('coordinatesHelp')}
      eyebrow={t('waypointLabel')}
      open={state != null}
      restoreFocusElement={restoreFocusElement}
      title={
        state?.kind === 'edit'
          ? t('editWaypoint', { number: state.index + 1 })
          : t('addCoordinates')
      }
      onOpenChange={onOpenChange}
    >
      {state == null ? null : (
        <WaypointForm state={state} onOpenChange={onOpenChange} onSave={onSave} />
      )}
    </DialogFrame>
  );
}

function WaypointForm({ state, onOpenChange, onSave }: FormProps) {
  const t = useTranslations('routeEditor');
  const td = useTranslations('routeDraft');
  const latitudeRef = useRef<HTMLInputElement>(null);
  const errorId = useId();
  const [invalid, setInvalid] = useState<WaypointField | null>(null);
  const initial = state.kind === 'edit' ? state.waypoint : null;
  const number = state.index + 1;
  const messages = {
    latitude: t('latitudeError'),
    longitude: t('longitudeError'),
    speedKmh: td('waypointSpeed', { number }),
    pauseSeconds: td('waypointPause', { number }),
  };

  useEffect(() => {
    // Run after the dialog portal mounts and Radix sets its default focus.
    const frame = window.requestAnimationFrame(() => latitudeRef.current?.focus());
    return () => window.cancelAnimationFrame(frame);
  }, []);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    event.stopPropagation();
    const result = parseWaypointInput(new FormData(event.currentTarget));
    if ('field' in result) {
      setInvalid(result.field);
      const input = event.currentTarget.elements.namedItem(result.field);
      if (input instanceof HTMLInputElement) input.focus();
      return;
    }
    onSave(result.waypoint);
  }

  function field(name: WaypointField) {
    return {
      id: `waypoint-${name}`,
      name,
      defaultValue: initial?.[name] ?? '',
      inputMode: 'decimal' as const,
      'aria-invalid': invalid === name || undefined,
      'aria-describedby': invalid === name ? errorId : undefined,
      onChange: () => {
        if (invalid === name) setInvalid(null);
      },
    };
  }

  return (
    <form className="stack" noValidate onSubmit={submit}>
      {invalid == null ? null : (
        <div className="error" id={errorId} role="alert">
          {messages[invalid]}
        </div>
      )}
      <div className="split">
        <label htmlFor="waypoint-latitude">
          {t('latitude')}
          <TextInput {...field('latitude')} ref={latitudeRef} required />
        </label>
        <label htmlFor="waypoint-longitude">
          {t('longitude')}
          <TextInput {...field('longitude')} required />
        </label>
      </div>
      <div className="split">
        <label htmlFor="waypoint-speedKmh">
          {t('waypointSpeed')}
          <TextInput {...field('speedKmh')} />
        </label>
        <label htmlFor="waypoint-pauseSeconds">
          {t('waypointPause')}
          <TextInput {...field('pauseSeconds')} />
        </label>
      </div>
      <div className="ui-dialog-actions">
        <Button className="secondary" type="button" onClick={() => onOpenChange(false)}>
          {t('cancel')}
        </Button>
        <Button type="submit">
          {state.kind === 'edit' ? t('saveCoordinates') : t('addWaypoint')}
        </Button>
      </div>
    </form>
  );
}
