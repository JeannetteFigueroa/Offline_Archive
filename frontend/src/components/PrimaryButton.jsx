function PrimaryButton({
  type = "submit",
  onClick,
  disabled,
  children,
  className = ""
}) {
  return (
    <button
      type={type}
      className={`primary-button ${className}`.trim()}
      onClick={onClick}
      disabled={disabled}
    >
      <span>{children}</span>
      <span aria-hidden="true">→</span>
    </button>
  );
}

export default PrimaryButton;
