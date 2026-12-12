variable "cluster_id" {
  description = "Unique A8S cluster UUID."
  type        = string
}

variable "cluster_name" {
  description = "Human-readable cluster name."
  type        = string
}

variable "placement_index" {
  description = "Placement index for multi-placement / hybrid deployments."
  type        = number
  default     = 0
}

variable "enable_cloud_nat" {
  description = "Whether this placement should create a Cloud Router & Cloud NAT for private-only nodes."
  type        = bool
  default     = true
}

variable "control_plane_count" {
  description = "Number of Kubernetes control-plane nodes in this placement."
  type        = number
  default     = 1
}

variable "worker_count" {
  description = "Number of Kubernetes worker nodes in this placement."
  type        = number
  default     = 0
}

variable "control_plane_index_offset" {
  description = "Offset for control-plane node numbering in hybrid clusters."
  type        = number
  default     = 0
}

variable "worker_index_offset" {
  description = "Offset for worker node numbering in hybrid clusters."
  type        = number
  default     = 0
}

variable "region_code" {
  description = "GCP zone (e.g. asia-southeast1-b)."
  type        = string
  default     = "asia-southeast1-b"
}

variable "control_plane_instance_type" {
  description = "GCP machine type for control-plane nodes."
  type        = string
  default     = "e2-medium"
}

variable "worker_instance_type" {
  description = "GCP machine type for worker nodes."
  type        = string
  default     = "e2-medium"
}

variable "control_plane_instance_types" {
  description = "Optional per-node list of GCP machine types for control-plane nodes."
  type        = list(string)
  default     = []
}

variable "worker_instance_types" {
  description = "Optional per-node list of GCP machine types for worker nodes."
  type        = list(string)
  default     = []
}

variable "disk_gb" {
  description = "Boot disk size in GB."
  type        = number
  default     = 50
}

variable "ssh_user" {
  description = "Linux SSH user for Ansible."
  type        = string
  default     = "ubuntu"
}

variable "ssh_public_key" {
  description = "SSH public key injected into VM metadata."
  type        = string
}

variable "enable_wireguard_firewall" {
  description = "Open UDP 51820 for Hybrid WireGuard mesh."
  type        = bool
  default     = false
}

variable "provider_config" {
  description = "Optional provider-specific overrides (network, subnetwork, project_id, zones)."
  type        = any
  default     = {}
}

variable "public_ip_nodes" {
  description = "List of node names (e.g. ['master01']) that should receive a Public IP."
  type        = list(string)
  default     = []
}
