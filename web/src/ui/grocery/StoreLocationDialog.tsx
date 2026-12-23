import { useState } from 'react';
import { str } from '../../core/i18n';
import { capTo } from '../../domain/caps';
import {
  STORE_LOCATION_DEFAULTS,
  storeNameOr,
  type GroceryList,
  type StoreLocation,
} from '../../domain/grocery/models';
import { BottomSheet, Button, ConnectedButtonGroup, Icon, ListGroup, Switch, TextField } from '../kit';
import { FormSheetColumn } from '../pantry/ItemForm';
import './grocery.css';

const RADIUS_OPTIONS = [100, 150, 250] as const;

/**
 * "Store for Groceries" (DESIGN 20.15; StoreLocationSheet in the app): the list's store, its place from the phone's
 * location, and whether being there starts store mode.
 */
export function StoreLocationDialog({
  list,
  onSave,
  onRemove,
  onDismiss,
  onLocated,
}: {
  list: GroceryList;
  onSave: (location: StoreLocation) => void;
  onRemove: () => void;
  onDismiss: () => void;
  /** The browser gave the location: not every browser says so by itself. */
  onLocated: () => void;
}) {
  const existing = list.storeLocation ?? null;
  const [name, setName] = useState(existing ? storeNameOr(existing, list.name) : '');
  const [address, setAddress] = useState(existing?.address ?? '');
  const [lat, setLat] = useState<number | null>(existing?.lat ?? null);
  const [lng, setLng] = useState<number | null>(existing?.lng ?? null);
  const [radiusMeters, setRadiusMeters] = useState<number>(
    existing?.radiusMeters ?? STORE_LOCATION_DEFAULTS.radiusMeters,
  );
  const [autoInStore, setAutoInStore] = useState<boolean>(existing?.autoInStore ?? true);
  const [exitUnpack, setExitUnpack] = useState<boolean>(existing?.exitUnpack ?? true);
  const [found, setFound] = useState(false);
  const [locating, setLocating] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const captureCurrentLocation = () => {
    if (typeof navigator === 'undefined' || !navigator.geolocation) {
      setError(str('grocery_store_location_unavailable'));
      return;
    }
    setLocating(true);
    setError(null);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLat(pos.coords.latitude);
        setLng(pos.coords.longitude);
        setFound(true);
        onLocated();
        setLocating(false);
      },
      (err) => {
        setLocating(false);
        setError(
          err.code === err.PERMISSION_DENIED
            ? str('grocery_store_location_denied')
            : str('grocery_store_location_unavailable'),
        );
      },
      { enableHighAccuracy: true, timeout: 10_000, maximumAge: 60_000 },
    );
  };

  const canSave = name.trim() !== '' && lat !== null && lng !== null && !locating;
  const save = () => {
    if (!canSave || lat === null || lng === null) return;
    onSave({
      name: name.trim(),
      address: address.trim() || list.name,
      lat,
      lng,
      radiusMeters,
      autoInStore,
      exitUnpack,
    });
  };

  return (
    <BottomSheet label={str('grocery_store_title', list.name)} onDismiss={onDismiss} testId="sheet_store_location">
      <FormSheetColumn
        look
        title={str('grocery_store_title', list.name)}
        button={
          <Button primary disabled={!canSave} onClick={save} data-testid="store_location_save">
            {str('action_save')}
          </Button>
        }
      >
        <div className="sn-store-sheet">
          <p className="t-body-medium c-on-surface-variant sn-store-sheet__hint">
            {str('grocery_store_location_hint')}
          </p>
          <TextField
            label={str('grocery_store_name_label')}
            value={name}
            onValueChange={(v) => setName(capTo(v, STORE_LOCATION_DEFAULTS.maxNameLength))}
            autoCapitalize="words"
            data-testid="store_location_name"
          />
          <TextField
            label={str('grocery_store_address_label')}
            placeholder={str('grocery_store_address_hint')}
            value={address}
            onValueChange={(v) => setAddress(v.slice(0, 120))}
            autoCapitalize="words"
            data-testid="store_location_address"
          />
          <Button
            variant="tonal"
            full
            icon="round/my_location"
            disabled={locating}
            onClick={captureCurrentLocation}
            data-testid="store_use_current_location"
          >
            {locating ? str('grocery_store_locating') : str('grocery_store_use_current')}
          </Button>
          {found && lat !== null && lng !== null && (
            <div className="sn-store-sheet__coords t-body-small" data-testid="store_location_coords">
              <Icon name="round/location_on" size={16} />
              <span>{str('grocery_store_coords_saved', lat, lng)}</span>
            </div>
          )}
          {error && (
            <p className="t-body-small c-error sn-store-sheet__error" role="alert">
              {error}
            </p>
          )}
          <div className="sn-store-sheet__group">
            <span className="sn-control-label t-button-medium">{str('grocery_store_radius')}</span>
            <ConnectedButtonGroup
              label={str('grocery_store_radius')}
              options={RADIUS_OPTIONS}
              selected={RADIUS_OPTIONS.find((m) => m === radiusMeters) ?? null}
              optionKey={String}
              optionLabel={(meters) => str('grocery_store_radius_m', meters)}
              optionTestId={(meters) => `store_radius_${meters}`}
              onPick={setRadiusMeters}
            />
          </div>
          <ListGroup>
            <StoreSwitch
              title={str('grocery_store_auto_enter')}
              summary={str('grocery_store_auto_enter_sub')}
              checked={autoInStore}
              onCheckedChange={setAutoInStore}
              testId="store_location_auto_enter"
            />
            <StoreSwitch
              title={str('grocery_store_auto_exit')}
              summary={str('grocery_store_auto_exit_sub')}
              checked={exitUnpack}
              onCheckedChange={setExitUnpack}
              testId="store_location_auto_exit"
            />
          </ListGroup>
          {existing && (
            <Button variant="text" danger full onClick={onRemove} data-testid="store_location_remove">
              {str('grocery_store_remove')}
            </Button>
          )}
        </div>
      </FormSheetColumn>
    </BottomSheet>
  );
}

function StoreSwitch({
  title,
  summary,
  checked,
  onCheckedChange,
  testId,
}: {
  title: string;
  summary: string;
  checked: boolean;
  onCheckedChange: (checked: boolean) => void;
  testId: string;
}) {
  return (
    <label className="sn-segment sn-action-row sn-action-row--switch">
      <span className="sn-row-lines">
        <span className="t-row-title">{title}</span>
        <span className="t-row-supporting c-on-surface-variant">{summary}</span>
      </span>
      <Switch checked={checked} onCheckedChange={onCheckedChange} data-testid={testId} />
    </label>
  );
}
