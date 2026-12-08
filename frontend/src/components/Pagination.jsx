export default function Pagination({ pageData, onPageChange }) {
  if (!pageData || pageData.totalPages <= 1) {
    return null;
  }

  return (
    <div className="pagination-bar space-between">
      <span className="muted" style={{ fontSize: '0.84rem' }}>
        Page {pageData.page + 1} of {pageData.totalPages} ({pageData.totalElements} items)
      </span>
      <div className="row" style={{ gap: '8px' }}>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={pageData.first}
          onClick={() => onPageChange(pageData.page - 1)}
        >
          Previous
        </button>
        <button
          type="button"
          className="btn btn-secondary btn-sm"
          disabled={pageData.last}
          onClick={() => onPageChange(pageData.page + 1)}
        >
          Next
        </button>
      </div>
    </div>
  );
}
