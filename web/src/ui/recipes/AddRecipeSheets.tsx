import { useState } from 'react';
import { str } from '../../core/i18n';
import type { RecipeContent } from '../../domain/recipes/models';
import { parsePastedRecipe } from '../../domain/recipes/paste';
import { ActionRow, BottomSheet, Button, ListGroup, TextArea } from '../kit';
import { FormSheetColumn } from '../pantry/ItemForm';

/** Choices for adding a recipe on the web: manual entry or pasting recipe text / JSON-LD (zero backend). */
export function AddRecipeSheet({
  onManual,
  onPaste,
  onDismiss,
}: {
  onManual: () => void;
  onPaste: () => void;
  onDismiss: () => void;
}) {
  return (
    <BottomSheet label={str('recipe_add')} onDismiss={onDismiss} testId="sheet_add_recipe">
      <div className="sn-form-sheet sn-form-sheet--look">
        <div className="sn-form-sheet__fields">
          <h2 className="t-sheet-title">{str('recipe_add')}</h2>
          <ListGroup className="sn-group--field">
            <ActionRow
              icon="round/edit"
              title={str('recipe_add_manual')}
              summary={str('web_recipe_add_manual_hint')}
              onClick={onManual}
              testId="add_recipe_manual"
            />
            <ActionRow
              icon="round/content_paste"
              title={str('web_recipe_add_paste')}
              summary={str('web_recipe_add_paste_hint')}
              onClick={onPaste}
              testId="add_recipe_paste"
            />
          </ListGroup>
        </div>
      </div>
    </BottomSheet>
  );
}

/** Paste recipe text or JSON-LD markup and prefill the manual editor so the user can review and save. */
export function PasteRecipeSheet({
  onParsed,
  onDismiss,
}: {
  onParsed: (content: RecipeContent) => void;
  onDismiss: () => void;
}) {
  const [text, setText] = useState('');
  const [submitted, setSubmitted] = useState(false);
  const submit = () => {
    setSubmitted(true);
    const parsed = parsePastedRecipe(text);
    if (parsed) onParsed(parsed);
  };
  return (
    <BottomSheet label={str('web_recipe_paste_title')} onDismiss={onDismiss} testId="sheet_paste_recipe">
      <FormSheetColumn
        look
        title={str('web_recipe_paste_title')}
        button={
          <Button primary onClick={submit} data-testid="paste_recipe_submit">
            {str('web_recipe_paste_parse')}
          </Button>
        }
      >
        <div className="sn-paste-field">
          <TextArea
            label={str('web_recipe_paste_field')}
            value={text}
            onValueChange={setText}
            placeholder={str('web_recipe_paste_placeholder')}
            error={submitted && text.trim() === '' ? str('web_recipe_paste_empty') : undefined}
            data-autofocus=""
            data-testid="paste_recipe_field"
          />
        </div>
      </FormSheetColumn>
    </BottomSheet>
  );
}
