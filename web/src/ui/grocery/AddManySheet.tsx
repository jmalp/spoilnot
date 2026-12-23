import { amountText } from '../pantry/labels';
import { useState } from 'react';
import { plural, str } from '../../core/i18n';
import { AddMany, lineKey, type ManyLine } from '../../domain/grocery/addMany';
import type { BuyHint } from '../../domain/grocery/buyHints';
import { GroceryRules } from '../../domain/grocery/models';
import {
  BottomSheet,
  Button,
  Checkbox,
  Dialog,
  Icon,
  LabelChip,
  ListGroup,
  PillField,
  TextField,
  VoiceButton,
} from '../kit';
import { FormSheetColumn } from '../pantry/ItemForm';
import './grocery.css';

/**
 * "Add several items" (DESIGN 5.3): say, type or paste them, check the list, and add them in one tap. Ones the
 * speaker wasn't sure about and ones [onList] start unchecked. [details] is the line under each item, if any.
 */
export function AddManySheet({
  initial,
  products,
  onList = new Set(),
  details = () => null,
  onAdd,
  onDismiss,
}: {
  initial: ManyLine[];
  products: string[];
  onList?: Set<string>;
  details?: (text: string) => string | null;
  onAdd: (texts: string[]) => void;
  onDismiss: () => void;
}) {
  const [lines, setLines] = useState(initial);
  // Ticked or not by hand, by name; the others follow their default.
  const [choices, setChoices] = useState<Record<string, boolean>>({});
  const [text, setText] = useState('');
  const [nothing, setNothing] = useState(false);
  const [editing, setEditing] = useState<number | null>(null);
  const selected = (line: ManyLine) => choices[lineKey(line)] ?? (!line.unsure && !onList.has(lineKey(line)));
  const chosen = lines.filter(selected);
  const take = (more: ManyLine[]) => {
    setNothing(more.length === 0);
    setLines((now) => AddMany.merge(now, more));
    if (more.length > 0) setText('');
  };
  const read = () => {
    if (text.trim() !== '') take(AddMany.typed(text, products));
  };
  const edited = editing === null ? undefined : lines[editing];
  return (
    <>
      <BottomSheet label={str('add_many_title')} onDismiss={onDismiss} testId="sheet_add_many">
        <FormSheetColumn
          look
          title={str('add_many_title')}
          supporting={<p className="t-body-medium c-on-surface-variant">{str('add_many_help')}</p>}
          button={
            <Button
              primary
              disabled={chosen.length === 0}
              onClick={() => onAdd(chosen.map((l) => l.text))}
              data-testid="add_many_confirm"
            >
              {chosen.length > 0 ? plural('recipe_add_items', chosen.length, chosen.length) : str('recipe_add_none')}
            </Button>
          }
        >
          <PillField
            className="sn-add-many__field"
            placeholder={str(lines.length === 0 ? 'add_many_field' : 'add_many_more')}
            value={text}
            onValueChange={(v) => {
              setText(v);
              setNothing(false);
            }}
            maxLength={AddMany.MAX_TEXT_LENGTH}
            autoCapitalize="sentences"
            autoComplete="off"
            enterKeyHint="done"
            data-testid="add_many_field"
            onKeyDown={(e) => {
              if (e.key !== 'Enter') return;
              e.preventDefault();
              read();
            }}
            onPaste={(e) => {
              // A field drops the line breaks of what is pasted, and with them where each item ends.
              const pasted = e.clipboardData.getData('text');
              if (!pasted.trim().includes('\n')) return;
              e.preventDefault();
              take(AddMany.typed(pasted.slice(0, AddMany.MAX_TEXT_LENGTH), products));
            }}
            trailing={
              text === '' ? (
                <VoiceButton onText={(said) => take(AddMany.spoken(said, products))} />
              ) : (
                <button
                  type="button"
                  className="sn-pill-add m3-state"
                  aria-label={str('add_many_read')}
                  title={str('add_many_read')}
                  data-testid="add_many_read"
                  onClick={read}
                >
                  <Icon name="round/add" />
                </button>
              )
            }
          />
          <p className="t-body-medium c-on-surface-variant sn-add-many__nothing" role="status">
            {nothing ? str('add_many_nothing') : ''}
          </p>
          {lines.length > 0 && (
            <ListGroup className="sn-group--field">
              {lines.map((line, i) => {
                const under = details(line.text);
                const key = lineKey(line);
                return (
                  <label key={key} className="sn-segment sn-many-line" data-testid="many_line">
                    <Checkbox
                      checked={selected(line)}
                      onCheckedChange={(on) => setChoices({ ...choices, [key]: on })}
                      aria-label={line.text}
                    />
                    <div className="sn-many-line__text">
                      <span className="t-row-title sn-many-line__name">{line.text}</span>
                      {under && <span className="t-row-supporting c-on-surface-variant">{under}</span>}
                      {onList.has(key) ? (
                        <LabelChip text={str('recipe_on_the_list')} />
                      ) : (
                        line.unsure && <LabelChip text={str('add_many_not_sure')} />
                      )}
                    </div>
                    <Button
                      variant="text"
                      large
                      className="t-button-medium"
                      aria-label={str('recipe_change_item_description', line.text)}
                      onClick={(e) => {
                        e.preventDefault();
                        setEditing(i);
                      }}
                    >
                      {str('recipe_change_item')}
                    </Button>
                  </label>
                );
              })}
            </ListGroup>
          )}
        </FormSheetColumn>
      </BottomSheet>
      {edited && (
        <ChangeLineDialog
          line={edited}
          onSave={(changed) => {
            const line = { text: changed, unsure: false };
            const key = lineKey(line);
            setLines(lines.flatMap((l, i) => (i === editing ? [line] : lineKey(l) === key ? [] : [l])));
            setChoices({ ...choices, [key]: true });
            setEditing(null);
          }}
          onDismiss={() => setEditing(null)}
        />
      )}
    </>
  );
}

/** For what the phone misheard: the line as text, "2 lb chicken". */
function ChangeLineDialog({
  line,
  onSave,
  onDismiss,
}: {
  line: ManyLine;
  onSave: (text: string) => void;
  onDismiss: () => void;
}) {
  const [text, setText] = useState(line.text);
  return (
    <Dialog
      title={str('add_many_change_title')}
      onDismiss={onDismiss}
      actions={
        <>
          <Button variant="text" className="t-button-medium" onClick={onDismiss}>
            {str('action_cancel')}
          </Button>
          <Button
            variant="text"
            className="t-button-medium"
            disabled={lineKey({ text }) === ''}
            onClick={() => onSave(text.trim())}
          >
            {str('action_save')}
          </Button>
        </>
      }
    >
      <TextField
        label={str('field_name')}
        value={text}
        onValueChange={(v) => setText(v.slice(0, GroceryRules.MAX_NAME_LENGTH))}
        data-testid="many_line_field"
      />
    </Dialog>
  );
}

/** "You have 2 at home. Thrown away 3 times lately. Buy less?" */
export const buyHintText = (hint: BuyHint | null): string | null =>
  hint &&
  [
    hint.have !== null && str('grocery_hint_have', amountText(hint.have, hint.unit)),
    hint.thrown !== null && str('grocery_hint_thrown', String(hint.thrown)),
  ]
    .filter((part) => part !== false)
    .join(' ');
