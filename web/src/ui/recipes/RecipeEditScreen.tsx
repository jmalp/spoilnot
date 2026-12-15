import { useState, type ReactNode } from 'react';
import { messageId } from '../../core/errors';
import { useObservable } from '../../core/hooks';
import { str } from '../../core/i18n';
import { useHouseholdSession, useServices } from '../../core/services';
import { formNumber, RecipeForms, type FormProblem, type RecipeForm } from '../../domain/recipes/form';
import type { Recipe, RecipeContent } from '../../domain/recipes/models';
import { Button, Dialog, Progress, TextArea, TextField, useSnackbars } from '../kit';
import { DetailScaffold, EmptyState } from '../Scaffold';
import { PasteRecipeSheet } from './AddRecipeSheets';
import './recipes.css';

/** Create or edit a recipe (DESIGN 5.5): one ingredient and one step per line, optional Paste fill when creating. */
export function RecipeEditScreen({
  recipeId,
  initialContent = null,
  onBack,
  onCreated,
  onOpenExisting,
}: {
  /** Null when creating a new recipe; an existing recipe id when editing. */
  recipeId: string | null;
  /** Optional prefill (e.g. parsed from pasted text or JSON-LD) when creating. */
  initialContent?: RecipeContent | null;
  onBack: () => void;
  onCreated?: (recipeId: string) => void;
  onOpenExisting?: (recipeId: string) => void;
}) {
  const { recipes } = useServices();
  const box = useObservable(recipes.box$, null);
  const creating = recipeId === null;
  const recipe = creating ? null : (box?.recipes.find((r) => r.id === recipeId) ?? null);
  const [pasting, setPasting] = useState(false);
  const [draftOverride, setDraftOverride] = useState<{ version: number; content: RecipeContent } | null>(null);
  const effectiveInitial = draftOverride?.content ?? initialContent;
  const title = str(creating ? 'recipe_new' : 'recipe_edit');
  const testId = creating ? 'screen_recipe_create' : 'screen_recipe_edit';
  const pasteAction = creating ? (
    <Button variant="tonal" icon="round/content_paste" onClick={() => setPasting(true)} data-testid="recipe_open_paste">
      {str('web_recipe_paste_title')}
    </Button>
  ) : undefined;

  if (!creating && box === null) {
    return (
      <DetailScaffold title={title} onBack={onBack} testId={testId} header="pushed">
        <div className="sn-centered">
          <Progress />
        </div>
      </DetailScaffold>
    );
  }
  if (!creating && recipe === null) {
    return (
      <DetailScaffold title={title} onBack={onBack} testId={testId} header="pushed">
        <EmptyState icon="round/delete" message={str('recipe_gone')} />
      </DetailScaffold>
    );
  }
  return (
    <>
      {/* Keyed: starts from the recipe (or pasted draft) once and keeps what is typed even if remote data updates. */}
      <RecipeFormScaffold
        key={creating ? `new-${draftOverride?.version ?? 0}` : recipe!.id}
        title={title}
        testId={testId}
        actions={pasteAction}
        recipe={recipe}
        initialContent={effectiveInitial}
        existingRecipes={box?.recipes ?? []}
        onBack={onBack}
        onSaved={(savedId) => {
          if (creating && onCreated) onCreated(savedId);
          else onBack();
        }}
        onOpenExisting={(id) => (onOpenExisting ? onOpenExisting(id) : onBack())}
      />
      {pasting && (
        <PasteRecipeSheet
          onDismiss={() => setPasting(false)}
          onParsed={(parsed) => {
            setDraftOverride((prev) => ({ version: (prev?.version ?? 0) + 1, content: parsed }));
            setPasting(false);
          }}
        />
      )}
    </>
  );
}

const formEquals = (a: RecipeForm, b: RecipeForm) =>
  a.title === b.title &&
  a.sourceUrl === b.sourceUrl &&
  a.imageUrl === b.imageUrl &&
  a.servings === b.servings &&
  a.prepMinutes === b.prepMinutes &&
  a.cookMinutes === b.cookMinutes &&
  a.totalMinutes === b.totalMinutes &&
  a.ingredients === b.ingredients &&
  a.steps === b.steps &&
  a.notes === b.notes &&
  a.tags === b.tags;

function RecipeFormScaffold({
  title,
  testId,
  actions,
  recipe,
  initialContent,
  existingRecipes,
  onBack,
  onSaved,
  onOpenExisting,
}: {
  title: string;
  testId: string;
  actions?: ReactNode;
  recipe: Recipe | null;
  initialContent: RecipeContent | null;
  existingRecipes: Recipe[];
  onBack: () => void;
  onSaved: (recipeId: string) => void;
  onOpenExisting: (recipeId: string) => void;
}) {
  const me = useHouseholdSession();
  const { recipeService } = useServices();
  const snackbars = useSnackbars();
  const baseContent = recipe?.content ?? initialContent;
  const [initialForm] = useState<RecipeForm>(() => (baseContent ? RecipeForms.from(baseContent) : RecipeForms.empty()));
  const [form, setForm] = useState<RecipeForm>(initialForm);
  const [showProblems, setShowProblems] = useState(false);
  const [saving, setSaving] = useState(false);
  const [duplicate, setDuplicate] = useState<Recipe | null>(null);
  const [confirmDiscard, setConfirmDiscard] = useState(false);
  const dirty = !saving && !formEquals(form, initialForm);
  const requestBack = () => {
    if (dirty) setConfirmDiscard(true);
    else onBack();
  };
  const problems: Set<FormProblem> = showProblems ? RecipeForms.problems(form) : new Set();
  const set = (change: Partial<RecipeForm>) => setForm({ ...form, ...change });
  const numberError = (value: string) =>
    problems.has('number') && value.trim() !== '' && formNumber(value) === null
      ? str('recipe_number_invalid')
      : undefined;

  const submit = (saveCopy = false) => {
    setShowProblems(true);
    if (RecipeForms.problems(form).size > 0 || saving) return;
    const actor = { uid: me.user.uid, name: me.displayName };
    const nextContent = RecipeForms.toContent(form, baseContent);
    setSaving(true);
    if (recipe !== null) {
      recipeService
        .update(me.householdId, actor, recipe.id, nextContent)
        .then(
          () => onSaved(recipe.id),
          (e: unknown) => snackbars.show(str(messageId(e))),
        )
        .finally(() => setSaving(false));
      return;
    }
    recipeService
      .save(me.householdId, actor, nextContent, existingRecipes, saveCopy)
      .then(
        (result) => {
          if (result.kind === 'alreadySaved') {
            setDuplicate(result.existing);
          } else {
            setDuplicate(null);
            snackbars.show(str('recipe_saved'));
            onSaved(result.recipeId);
          }
        },
        (e: unknown) => snackbars.show(str(messageId(e))),
      )
      .finally(() => setSaving(false));
  };

  return (
    // A pushed screen of the 2026-11 look (DESIGN 19.7): the round Back over the title, Save pinned at the bottom.
    <DetailScaffold
      title={title}
      onBack={requestBack}
      testId={testId}
      header="pushed"
      actions={actions}
      bottomBar={
        <Button primary busy={saving} onClick={() => submit(false)} data-testid="recipe_save">
          {str('action_save')}
        </Button>
      }
    >
      <div className="sn-recipe-form">
        <TextField
          label={str('recipe_field_title')}
          value={form.title}
          onValueChange={(title) => set({ title })}
          autoCapitalize="sentences"
          error={
            problems.has('titleMissing')
              ? str('recipe_title_missing')
              : problems.has('titleTooLong')
                ? str('recipe_title_too_long')
                : undefined
          }
          data-testid="recipe_field_title"
        />
        <TextField
          label={str('recipe_link')}
          value={form.sourceUrl}
          onValueChange={(sourceUrl) => set({ sourceUrl })}
          supportingText={str('optional')}
          error={problems.has('sourceUrl') ? str('recipe_link_invalid') : undefined}
          type="url"
          inputMode="url"
          autoCapitalize="off"
          data-testid="recipe_field_source_url"
        />
        <TextField
          label={str('recipe_field_image')}
          value={form.imageUrl}
          onValueChange={(imageUrl) => set({ imageUrl })}
          supportingText={str('optional')}
          error={problems.has('imageUrl') ? str('recipe_image_invalid') : undefined}
          type="url"
          inputMode="url"
          autoCapitalize="off"
        />
        <TextField
          label={str('recipe_field_servings')}
          value={form.servings}
          onValueChange={(servings) => set({ servings })}
          error={numberError(form.servings)}
          inputMode="numeric"
          data-testid="recipe_field_servings"
        />
        <div className="sn-recipe-form__times">
          {(
            [
              ['prepMinutes', 'recipe_field_prep'],
              ['cookMinutes', 'recipe_field_cook'],
              ['totalMinutes', 'recipe_field_total'],
            ] as const
          ).map(([field, label]) => (
            <TextField
              key={field}
              label={str(label)}
              value={form[field]}
              onValueChange={(v) => set({ [field]: v })}
              error={numberError(form[field])}
              inputMode="numeric"
            />
          ))}
        </div>
        <TextArea
          label={str('recipe_field_ingredients')}
          value={form.ingredients}
          onValueChange={(ingredients) => set({ ingredients })}
          supportingText={str('recipe_field_lines_hint')}
          autoCapitalize="sentences"
          data-testid="recipe_field_ingredients"
        />
        <TextArea
          label={str('recipe_field_steps')}
          value={form.steps}
          onValueChange={(steps) => set({ steps })}
          supportingText={str('recipe_field_lines_hint')}
          autoCapitalize="sentences"
          data-testid="recipe_field_steps"
        />
        <TextArea
          label={str('recipe_notes')}
          value={form.notes}
          onValueChange={(notes) => set({ notes })}
          supportingText={str('optional')}
          autoCapitalize="sentences"
          data-testid="recipe_field_notes"
        />
        <TextField
          label={str('recipe_field_tags')}
          value={form.tags}
          onValueChange={(tags) => set({ tags })}
          supportingText={str('recipe_field_tags_hint')}
          autoCapitalize="sentences"
        />
        {duplicate && (
          <Dialog
            title={str('recipe_already_saved')}
            titleClassName="t-dialog-title"
            onDismiss={() => setDuplicate(null)}
            actions={
              <>
                <Button variant="text" onClick={() => submit(true)} data-testid="recipe_save_copy">
                  {str('recipe_save_copy')}
                </Button>
                <Button
                  variant="text"
                  onClick={() => {
                    const id = duplicate.id;
                    setDuplicate(null);
                    onOpenExisting(id);
                  }}
                  data-testid="recipe_open_existing"
                >
                  {str('home_use_it_up_open')}
                </Button>
              </>
            }
          >
            <p>{str('recipe_already_saved_body', duplicate.content.title)}</p>
          </Dialog>
        )}
        {confirmDiscard && (
          <Dialog
            title={str('recipe_discard_title')}
            titleClassName="t-dialog-title"
            onDismiss={() => setConfirmDiscard(false)}
            actions={
              <>
                <Button variant="text" onClick={() => setConfirmDiscard(false)} data-testid="recipe_keep_editing">
                  {str('recipe_keep_editing')}
                </Button>
                <Button
                  variant="text"
                  danger
                  onClick={() => {
                    setConfirmDiscard(false);
                    onBack();
                  }}
                  data-testid="recipe_discard_confirm"
                >
                  {str('recipe_discard_action')}
                </Button>
              </>
            }
          >
            <p>{str('recipe_discard_body')}</p>
          </Dialog>
        )}
      </div>
    </DetailScaffold>
  );
}
