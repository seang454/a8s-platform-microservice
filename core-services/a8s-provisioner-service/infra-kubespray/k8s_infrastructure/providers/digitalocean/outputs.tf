output "nodes" {
  description = "Standardized A8S node list for Kubespray / WireGuard inventory generation and DB persistence."
  value = concat(
    [
      for idx, node in module.digitalocean_cluster.control_plane_nodes : {
        name          = format("master%02d", var.control_plane_index_offset + idx + 1)
        instance_name = node.instance_name
        role          = "control_plane"
        cloud         = "digitalocean"
        zone          = node.zone
        machine_type  = node.machine_type
        public_ip     = node.public_ip
        private_ip    = node.private_ip
        behind_nat    = false
        ssh_user      = var.ssh_user
      }
    ],
    [
      for idx, node in module.digitalocean_cluster.worker_nodes : {
        name          = format("worker%02d", var.worker_index_offset + idx + 1)
        instance_name = node.instance_name
        role          = "worker"
        cloud         = "digitalocean"
        zone          = node.zone
        machine_type  = node.machine_type
        public_ip     = node.public_ip
        private_ip    = node.private_ip
        behind_nat    = false
        ssh_user      = var.ssh_user
      }
    ]
  )
}
