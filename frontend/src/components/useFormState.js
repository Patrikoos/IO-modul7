import { useState } from 'react';

// Stan formularza w stylu EventFormModal: wartości, błędy pól, błąd ogólny i flaga wysyłki.
export function useFormState(initialValues) {
  const [values, setValues] = useState(initialValues);
  const [fieldErrors, setFieldErrors] = useState({});
  const [errorMessage, setErrorMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setValues((prev) => ({ ...prev, [name]: value }));
    setFieldErrors(({ [name]: _removed, ...rest }) => rest);
  };

  // Pola formularza: wspólne propsy FormField dla danego id.
  const fieldProps = (id) => ({
    id,
    value: values[id],
    onChange: handleChange,
    error: fieldErrors[id],
    disabled: submitting
  });

  return {
    values,
    setValues,
    fieldErrors,
    setFieldErrors,
    errorMessage,
    setErrorMessage,
    submitting,
    setSubmitting,
    fieldProps
  };
}
