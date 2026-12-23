import { useState } from 'react';
import { str } from '../../core/i18n';
import { capTo } from '../../domain/caps';
import {
  STORE_LOCATION_DEFAULTS,
  storeNameOr,
  type GroceryList,
  type StoreLocation,
} from '../../domain/grocery/models';
import { BottomSheet, Button, Icon, SpoilNotChoiceChip, Switch, TextField } from '../kit';
import { FormSheetColumn } from '../pantry/ItemForm';
import './grocery.css';

const RADIUS_OPTIONS = [100, 150, 250] as const;

/**
 * Configure a grocery list's store location & geofence ($0 on-device GPS only, no paid Places API).
 * Captures the user's current GPS coordinates via browser Geolocation so Spoil Not can automatically
 * open In-Store Mode when they arrive at the store.
 */
export function StoreLocationDialog({
  list,
  onSave,
  onRemove,
  onDismiss,
}: {
  list: GroceryList;
  onSave: (location: StoreLocation) => void;
  onRemove: () => void;
  onDismiss: () => void;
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
    <BottomSheet label={str('grocery_store_location')} onDismiss={onDismiss} testId="sheet_store_location">
      <FormSheetColumn
        look
        title={str('grocery_store_location')}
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
          {lat !== null && lng !== null && (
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
            <div className="sn-store-sheet__radii" role="radiogroup" aria-label={str('grocery_store_radius')}>
              {RADIUS_OPTIONS.map((meters) => (
                <SpoilNotChoiceChip
                  key={meters}
                  radio
                  label={str('grocery_store_radius_m', meters)}
                  selected={radiusMeters === meters}
                  data-testid={`store_radius_${meters}`}
                  onClick={() => setRadiusMeters(meters)}
                />
              ))}
            </div>
          </div>
          <label className="sn-switch-row">
            <span className="t-row-title">{str('grocery_store_auto_enter')}</span>
            <Switch checked={autoInStore} onCheckedChange={setAutoInStore} data-testid="store_location_auto_enter" />
          </label>
          <label className="sn-switch-row">
            <span className="t-row-title">{str('grocery_store_auto_exit')}</span>
            <Switch checked={exitUnpack} onCheckedChange={setExitUnpack} data-testid="store_location_auto_exit" />
          </label>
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
